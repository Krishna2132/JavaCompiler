package rkcc.compiler.codegen;

import java.math.BigInteger;
import java.util.Optional;
import rkcc.compiler.ast.AstNode;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.semantic.SemanticNode;
import rkcc.compiler.semantic.TypedAst;
import rkcc.compiler.types.IntegerPromotion;
import rkcc.compiler.types.IntegerType;
import rkcc.compiler.types.RangeValidator;
import rkcc.compiler.types.TypeDescriptor;

/** Lowers SemanticNode statements and expressions into x86-64 NASM instructions. */
public class InstructionGenerator {
    private final AssemblyEmitter emitter;
    private final RegisterAllocator registers;
    private final MemoryAllocator memory;
    private final TypedAst typedAst;
    private final RangeValidator rangeValidator = new RangeValidator();
    private final ArithmeticInstructionGenerator arithmetic;
    private final BitwiseInstructionGenerator bitwise;

    public InstructionGenerator(
            AssemblyEmitter emitter,
            RegisterAllocator registers,
            MemoryAllocator memory,
            TypedAst typedAst) {
        this.emitter = emitter;
        this.registers = registers;
        this.memory = memory;
        this.typedAst = typedAst;
        this.arithmetic = new ArithmeticInstructionGenerator(emitter);
        this.bitwise = new BitwiseInstructionGenerator(emitter);
    }

    public void generateStatement(SemanticNode node) {
        switch (node.kind()) {
            case PROGRAM -> {
                for (SemanticNode child : node.children()) {
                    generateStatement(child);
                }
            }
            case BLOCK -> {
                memory.enterScope();
                try {
                    for (SemanticNode child : node.children()) {
                        generateStatement(child);
                    }
                } finally {
                    memory.exitScope();
                }
            }
            case VARIABLE_DECLARATION -> {
                IntegerType targetType = requireType(node.typeName(), node);
                memory.declare(node.name(), targetType);
                if (!node.children().isEmpty()) {
                    SemanticNode init = node.child(0);
                    emitter.comment(targetType.typeName() + " " + node.name());
                    String reg = generateExpression(init);
                    store(node.name(), targetType, reg, resolveType(init));
                }
            }
            case ASSIGNMENT -> {
                IntegerType targetType = memory.lookupType(node.name());
                SemanticNode rhs = node.child(0);
                emitter.comment(node.name() + " = ...");
                String reg = generateExpression(rhs);
                store(node.name(), targetType, reg, resolveType(rhs));
            }
            case EXPRESSION_STATEMENT -> {
                String reg = generateExpression(node.child(0));
                registers.free(reg);
            }
            default -> throw new AssemblyException(
                    DiagnosticCode.GEN_UNSUPPORTED_OPERATION,
                    "Unsupported statement kind: " + node.kind(),
                    locationOf(node));
        }
        registers.assertAllFree();
    }

    private void store(String varName, IntegerType targetType, String reg, IntegerType exprType) {
        if (targetType == IntegerType.LONG && exprType != IntegerType.LONG) {
            emitter.emit("movsxd", RegisterAllocator.reg64(reg), RegisterAllocator.reg32(reg));
        }
        emitter.emit("mov", memory.operand(varName), RegisterAllocator.forType(reg, targetType));
        registers.free(reg);
    }

    private String generateExpression(SemanticNode node) {
        return switch (node.kind()) {
            case INTEGER_LITERAL -> emitIntegerLiteral(node);
            case CHARACTER_LITERAL -> emitCharLiteral(node);
            case IDENTIFIER -> emitLoad(node.name());
            case UNARY_EXPRESSION -> emitUnary(node);
            case BINARY_EXPRESSION -> emitBinary(node);
            case CAST_EXPRESSION -> emitCast(node);
            default -> throw new AssemblyException(
                    DiagnosticCode.GEN_UNSUPPORTED_OPERATION,
                    "Unsupported expression kind: " + node.kind(),
                    locationOf(node));
        };
    }

    private String emitIntegerLiteral(SemanticNode node) {
        String reg = registers.allocate();
        IntegerType type = resolveType(node);
        Optional<BigInteger> folded = constantFromTypedAst(node);
        BigInteger value = folded.orElseGet(() -> rangeValidator.parseJavaIntegerLiteral(node.literal()).value());

        if (type == IntegerType.LONG) {
            emitter.emit("mov", RegisterAllocator.reg64(reg), "0x" + Long.toHexString(value.longValue()));
        } else {
            emitter.emit("mov", RegisterAllocator.reg32(reg), Integer.toString(value.intValue()));
        }
        return reg;
    }

    private String emitCharLiteral(SemanticNode node) {
        String reg = registers.allocate();
        int code = constantFromTypedAst(node)
                .map(BigInteger::intValue)
                .orElseGet(() -> decodeCharLiteral(node.literal()));
        emitter.emit("mov", RegisterAllocator.reg32(reg), Integer.toString(code));
        return reg;
    }

    private String emitLoad(String name) {
        IntegerType type = memory.lookupType(name);
        String memOp = memory.operand(name);
        String reg = registers.allocate();
        switch (type) {
            case BYTE, SHORT -> emitter.emit("movsx", RegisterAllocator.reg32(reg), memOp);
            case CHAR -> emitter.emit("movzx", RegisterAllocator.reg32(reg), memOp);
            case INT -> emitter.emit("mov", RegisterAllocator.reg32(reg), memOp);
            case LONG -> emitter.emit("mov", RegisterAllocator.reg64(reg), memOp);
        }
        return reg;
    }

    private String emitUnary(SemanticNode node) {
        // Java allows -2147483648 and -9223372036854775808L only directly under unary minus.
        if ("-".equals(node.operator()) && node.child(0).kind() == SemanticNode.Kind.INTEGER_LITERAL) {
            String raw = node.child(0).literal();
            if ("2147483648".equals(raw)) {
                String reg = registers.allocate();
                emitter.emit("mov", RegisterAllocator.reg32(reg), "-2147483648");
                return reg;
            }
            if ("9223372036854775808L".equalsIgnoreCase(raw)) {
                String reg = registers.allocate();
                emitter.emit("mov", RegisterAllocator.reg64(reg), "0x8000000000000000");
                return reg;
            }
        }

        String reg = generateExpression(node.child(0));
        boolean isLong = resolveType(node) == IntegerType.LONG;
        switch (node.operator()) {
            case "+" -> { }
            case "-" -> arithmetic.negate(reg, isLong);
            case "~" -> bitwise.not(reg, isLong);
            default -> {
                registers.free(reg);
                throw new AssemblyException(
                        DiagnosticCode.GEN_UNSUPPORTED_OPERATION,
                        "Unsupported unary operator: " + node.operator(),
                        locationOf(node));
            }
        }
        return reg;
    }

    private String emitBinary(SemanticNode node) {
        SemanticNode leftNode = node.child(0);
        SemanticNode rightNode = node.child(1);
        String leftReg = generateExpression(leftNode);
        String rightReg = generateExpression(rightNode);

        IntegerType leftType = resolveType(leftNode);
        IntegerType rightType = resolveType(rightNode);
        String op = node.operator();

        if ("<<".equals(op) || ">>".equals(op) || ">>>".equals(op)) {
            boolean isLong = leftType == IntegerType.LONG;
            bitwise.shift(op, leftReg, rightReg, isLong);
            registers.free(rightReg);
            return leftReg;
        }

        boolean isLong = leftType == IntegerType.LONG || rightType == IntegerType.LONG;
        if (isLong && leftType != IntegerType.LONG) {
            emitter.emit("movsxd", RegisterAllocator.reg64(leftReg), RegisterAllocator.reg32(leftReg));
        }
        if (isLong && rightType != IntegerType.LONG) {
            emitter.emit("movsxd", RegisterAllocator.reg64(rightReg), RegisterAllocator.reg32(rightReg));
        }

        switch (op) {
            case "+" -> arithmetic.add(leftReg, rightReg, isLong);
            case "-" -> arithmetic.sub(leftReg, rightReg, isLong);
            case "*" -> arithmetic.mul(leftReg, rightReg, isLong);
            case "/" -> arithmetic.divide(leftReg, rightReg, isLong, false);
            case "%" -> arithmetic.divide(leftReg, rightReg, isLong, true);
            case "&" -> bitwise.and(leftReg, rightReg, isLong);
            case "|" -> bitwise.or(leftReg, rightReg, isLong);
            case "^" -> bitwise.xor(leftReg, rightReg, isLong);
            default -> {
                registers.free(rightReg);
                registers.free(leftReg);
                throw new AssemblyException(
                        DiagnosticCode.GEN_UNSUPPORTED_OPERATION,
                        "Unsupported binary operator: " + op,
                        locationOf(node));
            }
        }
        registers.free(rightReg);
        return leftReg;
    }

    private String emitCast(SemanticNode node) {
        SemanticNode inner = node.child(0);
        String reg = generateExpression(inner);
        IntegerType from = resolveType(inner);
        IntegerType to = requireType(node.typeName(), node);

        switch (to) {
            case LONG -> {
                if (from != IntegerType.LONG) {
                    emitter.emit("movsxd", RegisterAllocator.reg64(reg), RegisterAllocator.reg32(reg));
                }
            }
            case INT -> {
                if (from == IntegerType.LONG) {
                    emitter.emit("mov", RegisterAllocator.reg32(reg), RegisterAllocator.reg32(reg));
                }
            }
            case BYTE -> emitter.emit("movsx", RegisterAllocator.reg32(reg), RegisterAllocator.reg8(reg));
            case SHORT -> emitter.emit("movsx", RegisterAllocator.reg32(reg), RegisterAllocator.reg16(reg));
            case CHAR -> emitter.emit("movzx", RegisterAllocator.reg32(reg), RegisterAllocator.reg16(reg));
        }
        return reg;
    }

    private IntegerType resolveType(SemanticNode node) {
        if (typedAst != null && node.sourceNode() != null) {
            Optional<TypeDescriptor> annotated = typedAst.typeOf(node.sourceNode());
            if (annotated.isPresent() && annotated.get() instanceof IntegerType intType) {
                return intType;
            }
        }
        return switch (node.kind()) {
            case INTEGER_LITERAL -> rangeValidator.parseJavaIntegerLiteral(node.literal()).type();
            case CHARACTER_LITERAL -> IntegerType.CHAR;
            case IDENTIFIER -> memory.lookupType(node.name());
            case UNARY_EXPRESSION -> IntegerPromotion.unary(resolveType(node.child(0)));
            case BINARY_EXPRESSION -> {
                String op = node.operator();
                if ("<<".equals(op) || ">>".equals(op) || ">>>".equals(op)) {
                    yield IntegerPromotion.shift(resolveType(node.child(0)));
                }
                yield IntegerPromotion.binary(resolveType(node.child(0)), resolveType(node.child(1)));
            }
            case CAST_EXPRESSION, VARIABLE_DECLARATION -> requireType(node.typeName(), node);
            default -> throw new AssemblyException("Cannot resolve type for node: " + node.kind());
        };
    }

    private Optional<BigInteger> constantFromTypedAst(SemanticNode node) {
        if (typedAst == null || node.sourceNode() == null) {
            return Optional.empty();
        }
        return typedAst.constantOf(node.sourceNode());
    }

    private IntegerType requireType(String typeName, SemanticNode node) {
        return IntegerType.fromName(typeName).orElseThrow(() -> new AssemblyException(
                DiagnosticCode.GEN_UNSUPPORTED_OPERATION,
                "Unsupported type for x86 codegen: " + typeName,
                locationOf(node)));
    }

    private static SourceLocation locationOf(SemanticNode node) {
        return node.sourceNode() == null ? null : node.sourceNode().location().orElse(null);
    }

    private static int decodeCharLiteral(String raw) {
        if (raw == null || raw.length() < 3 || raw.charAt(0) != '\'' || raw.charAt(raw.length() - 1) != '\'') {
            throw new AssemblyException("Invalid character literal: " + raw);
        }
        String body = raw.substring(1, raw.length() - 1);
        if (body.length() == 1) {
            return body.charAt(0);
        }
        if (body.charAt(0) == '\\' && body.length() == 2) {
            return switch (body.charAt(1)) {
                case 'n' -> 10;
                case 'r' -> 13;
                case 't' -> 9;
                case 'b' -> 8;
                case 'f' -> 12;
                case 's' -> 32;
                case '\'' -> 39;
                case '"' -> 34;
                case '\\' -> 92;
                default -> Integer.parseInt(body.substring(1), 8);
            };
        }
        if (body.startsWith("\\u") && body.length() == 6) {
            return Integer.parseInt(body.substring(2), 16);
        }
        return Integer.parseInt(body.substring(1), 8);
    }
}
