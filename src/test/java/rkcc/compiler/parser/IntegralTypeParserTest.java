package rkcc.compiler.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import rkcc.compiler.ast.AstFormatter;
import rkcc.compiler.ast.CharacterLiteralNode;
import rkcc.compiler.ast.CompilationUnit;
import rkcc.compiler.ast.VariableDeclarationNode;
import rkcc.compiler.codegen.X86AssemblyGenerator;
import rkcc.compiler.core.AssemblyGenerationContext;
import rkcc.compiler.core.TypeRegistry;
import rkcc.compiler.diagnostics.CompilerException;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.diagnostics.DiagnosticCollector;
import rkcc.compiler.lexer.Lexer;

/**
 * Tests {@link IntegralTypeParser} and {@link TypeRegistry}-backed {@link Parser}
 * behavior for {@code byte}, {@code short}, {@code char}, {@code int}, and {@code long}.
 */
class IntegralTypeParserTest {

    private final Lexer lexer = new Lexer();

    @Test
    void parsesAllFiveIntegralDeclarationsAndCharacterLiterals() {
        Parser parser = new Parser();
        DiagnosticCollector diagnostics = new DiagnosticCollector();
        String source = "byte b = 127; short s = 32000; char ch = 'A'; int i = 10; long l = 100000L;";

        CompilationUnit unit = parser.parse(lexer.tokenizeToStream(source, diagnostics), diagnostics);

        assertTrue(diagnostics.isEmpty());
        assertEquals(5, unit.statements().size());
        assertEquals("byte", ((VariableDeclarationNode) unit.statements().get(0)).typeName());
        assertEquals("short", ((VariableDeclarationNode) unit.statements().get(1)).typeName());
        VariableDeclarationNode charDecl = (VariableDeclarationNode) unit.statements().get(2);
        assertEquals("char", charDecl.typeName());
        assertEquals("'A'", assertInstanceOf(CharacterLiteralNode.class,
                charDecl.initializer().orElseThrow()).lexeme());
        assertEquals("int", ((VariableDeclarationNode) unit.statements().get(3)).typeName());
        assertEquals("long", ((VariableDeclarationNode) unit.statements().get(4)).typeName());

        String formatted = new AstFormatter().format(unit);
        assertTrue(formatted.contains("CharacterLiteral: 'A'"));
    }

    @Test
    void delegatesAssemblyEmissionThroughIntegralTypeParserToX86Backend() {
        IntegralTypeParser typeParser = new IntegralTypeParser(new X86AssemblyGenerator());
        var stream = lexer.tokenizeToStream("int x = 1;");
        var typeNode = typeParser.parse(stream);
        String emitted = typeParser.generateAssembly(
                typeNode,
                new AssemblyGenerationContext(X86AssemblyGenerator.TARGET_NAME));
        assertTrue(emitted.contains("; x86-64 int TypeKeyword"));
    }

    @Test
    void customEmptyRegistryRejectsDeclarationsCleanly() {
        Parser emptyRegistryParser = new Parser(new TypeRegistry());
        DiagnosticCollector diagnostics = new DiagnosticCollector();

        CompilerException ex = assertThrows(
                CompilerException.class,
                () -> emptyRegistryParser.parse(lexer.tokenizeToStream("int a = 1;"), diagnostics));
        assertEquals(DiagnosticCode.SYN_UNEXPECTED_TOKEN, ex.getCode());
    }
}
