package rkcc.compiler.codegen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import rkcc.compiler.ast.AstNode;
import rkcc.compiler.core.AssemblyBackend;
import rkcc.compiler.core.AssemblyGenerationContext;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.semantic.SemanticAnalysisResult;
import rkcc.compiler.semantic.SemanticNode;
import rkcc.compiler.semantic.TypedAst;
import rkcc.compiler.types.IntegerType;
import rkcc.compiler.types.TypeCategory;
import rkcc.compiler.types.TypeDescriptor;

/** Generates complete Linux x86-64 NASM assembly from a validated SemanticNode tree. */
public class X86AssemblyGenerator implements AssemblyBackend {
    public static final String TARGET_NAME = "x86_64-nasm-proposed";

    @Override
    public String targetName() {
        return TARGET_NAME;
    }

    @Override
    public String emitAssembly(
            AstNode node,
            TypeDescriptor typeDescriptor,
            AssemblyGenerationContext context) {
        if (node == null || typeDescriptor == null || context == null) {
            throw new AssemblyException(
                    DiagnosticCode.GEN_INVALID_ASSEMBLY_OPERAND,
                    "node, typeDescriptor, and context must not be null",
                    null);
        }
        String arch = context.getTargetArchitecture();
        if (!arch.startsWith("x86_64")) {
            throw new AssemblyException(
                    DiagnosticCode.GEN_UNSUPPORTED_TARGET,
                    "Unsupported target architecture: " + arch,
                    node.location().orElse(null));
        }
        if (typeDescriptor.category() != TypeCategory.INTEGRAL
                && typeDescriptor.category() != TypeCategory.CHAR) {
            throw new AssemblyException(
                    DiagnosticCode.GEN_UNSUPPORTED_OPERATION,
                    "Unsupported type for x86-64 integral backend: " + typeDescriptor.typeName(),
                    node.location().orElse(null));
        }
        AssemblyEmitter emitter = new AssemblyEmitter();
        context.getSectionHint().ifPresent(emitter::section);
        emitter.comment("x86-64 " + typeDescriptor.typeName() + " " + node.nodeKind());
        return emitter.toString();
    }

    public String generate(SemanticNode program) {
        return generate(program, null);
    }

    public String generate(SemanticNode program, SemanticAnalysisResult analysis) {
        if (program == null) {
            throw new AssemblyException("Program AST must not be null");
        }
        if (analysis != null && !analysis.success()) {
            throw new AssemblyException("Cannot generate assembly when semantic analysis failed");
        }

        TypedAst typedAst = analysis == null ? null : analysis.typedAst();
        AssemblyEmitter body = new AssemblyEmitter();
        MemoryAllocator memory = new MemoryAllocator();
        RegisterAllocator registers = new RegisterAllocator();

        InstructionGenerator generator = new InstructionGenerator(body, registers, memory, typedAst);
        generator.generateStatement(program);

        AssemblyEmitter out = new AssemblyEmitter();
        out.raw("default rel");
        out.raw("global _start");
        out.blank();

        emitDataSection(out, memory);
        out.blank();

        out.section(".bss");
        out.raw("    __numbuf: resb 32");
        memory.emitBss(out);
        out.blank();

        out.section(".text");
        emitPrintHelper(out);
        out.blank();
        emitDivZeroHelper(out);
        out.blank();

        out.label("_start");
        out.append(body);
        emitVariablePrints(out, memory);
        out.emit("mov", "rax", "60");
        out.emit("xor", "rdi", "rdi");
        out.emit("syscall");
        return out.toString();
    }

    public void generateToFile(SemanticNode program, Path outputFile) {
        generateToFile(program, null, outputFile);
    }

    public void generateToFile(SemanticNode program, SemanticAnalysisResult analysis, Path outputFile) {
        try {
            Files.writeString(outputFile, generate(program, analysis));
        } catch (IOException e) {
            throw new AssemblyException("Failed to write assembly file: " + outputFile, e);
        }
    }

    private void emitDataSection(AssemblyEmitter out, MemoryAllocator memory) {
        out.section(".data");
        out.raw("    __div_zero_msg: db \"ArithmeticException: / by zero\", 10");
        out.raw("    __div_zero_len: equ $ - __div_zero_msg");
        for (Map.Entry<String, String> entry : memory.getRootVariables().entrySet()) {
            String name = entry.getKey();
            String label = entry.getValue();
            out.raw("    __lbl_" + label + ": db \"" + name + "=\"");
            out.raw("    __lbl_" + label + "_len: equ $ - __lbl_" + label);
        }
    }

    private void emitVariablePrints(AssemblyEmitter out, MemoryAllocator memory) {
        for (Map.Entry<String, String> entry : memory.getRootVariables().entrySet()) {
            String label = entry.getValue();
            IntegerType type = memory.getTypeByLabel(label);

            out.emit("mov", "eax", "1");
            out.emit("mov", "edi", "1");
            out.emit("lea", "rsi", "[__lbl_" + label + "]");
            out.emit("mov", "edx", "__lbl_" + label + "_len");
            out.emit("syscall");

            switch (type) {
                case BYTE -> out.emit("movsx", "rax", "byte [" + label + "]");
                case SHORT -> out.emit("movsx", "rax", "word [" + label + "]");
                case CHAR -> out.emit("movzx", "eax", "word [" + label + "]");
                case INT -> out.emit("movsxd", "rax", "dword [" + label + "]");
                case LONG -> out.emit("mov", "rax", "qword [" + label + "]");
            }
            out.emit("call", "__print_i64");
        }
    }

    /** Prints signed 64-bit integer in RAX followed by a newline via sys_write. */
    private void emitPrintHelper(AssemblyEmitter out) {
        out.label("__print_i64");
        out.emit("lea", "rsi", "[__numbuf + 31]");
        out.emit("mov", "byte [rsi]", "10");
        out.emit("xor", "r8d", "r8d");
        out.emit("test", "rax", "rax");
        out.emit("jns", ".pos");
        out.emit("mov", "r8d", "1");
        out.emit("neg", "rax");
        out.label(".pos");
        out.emit("mov", "rcx", "10");
        out.label(".loop");
        out.emit("xor", "edx", "edx");
        out.emit("div", "rcx");
        out.emit("add", "dl", "'0'");
        out.emit("dec", "rsi");
        out.emit("mov", "[rsi]", "dl");
        out.emit("test", "rax", "rax");
        out.emit("jnz", ".loop");
        out.emit("test", "r8d", "r8d");
        out.emit("jz", ".write");
        out.emit("dec", "rsi");
        out.emit("mov", "byte [rsi]", "'-'");
        out.label(".write");
        out.emit("lea", "rdx", "[__numbuf + 32]");
        out.emit("sub", "rdx", "rsi");
        out.emit("mov", "eax", "1");
        out.emit("mov", "edi", "1");
        out.emit("syscall");
        out.emit("ret");
    }

    private void emitDivZeroHelper(AssemblyEmitter out) {
        out.label("__div_zero");
        out.emit("mov", "eax", "1");
        out.emit("mov", "edi", "2");
        out.emit("lea", "rsi", "[__div_zero_msg]");
        out.emit("mov", "edx", "__div_zero_len");
        out.emit("syscall");
        out.emit("mov", "rax", "60");
        out.emit("mov", "rdi", "1");
        out.emit("syscall");
    }
}
