package rkcc.compiler.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import rkcc.compiler.ast.BinaryExpressionNode;
import rkcc.compiler.ast.CompilationUnit;
import rkcc.compiler.ast.VariableDeclarationNode;
import rkcc.compiler.diagnostics.CompilerException;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.diagnostics.DiagnosticCollector;
import rkcc.compiler.integration.CompilationResult;
import rkcc.compiler.integration.CompilationStage;
import rkcc.compiler.integration.CompilerPipeline;
import rkcc.compiler.lexer.Lexer;
import rkcc.compiler.lexer.LexicalException;
import rkcc.compiler.lexer.Token;
import rkcc.compiler.lexer.TokenType;

/**
 * Stress tests for {@link Lexer} and {@link Parser} covering CRLF/LF endings,
 * malformed literals, missing delimiters, deep unary/binary chains, and
 * Java operator precedence.
 */
class LexerParserStressTest {

    private final Lexer lexer = new Lexer();
    private final Parser parser = new Parser();
    private final CompilerPipeline pipeline = new CompilerPipeline();

    @Test
    void handlesEmptyWhitespaceTabsAndCrlfVsLfLocations() {
        List<Token> emptyTokens = lexer.tokenize("");
        assertEquals(1, emptyTokens.size());
        assertEquals(TokenType.EOF, emptyTokens.get(0).type());
        assertTrue(pipeline.compile("   \t \r\n\n  // comment\n/* block */\n").success());

        String crlf = "int a = 1;\r\n\tint b = 2;\r\n";
        String lf = "int a = 1;\n\tint b = 2;\n";
        List<Token> crlfTokens = lexer.tokenize(crlf);
        List<Token> lfTokens = lexer.tokenize(lf);
        assertEquals(crlfTokens.size(), lfTokens.size());
        for (int i = 0; i < crlfTokens.size(); i++) {
            assertEquals(crlfTokens.get(i).type(), lfTokens.get(i).type());
            assertEquals(crlfTokens.get(i).location().line(), lfTokens.get(i).location().line());
            assertEquals(crlfTokens.get(i).location().column(), lfTokens.get(i).location().column());
        }
    }

    @Test
    void rejectsInvalidCharactersMalformedLiteralsAndBadEscapes() {
        String[] lexicalBadInputs = {
                "int a = 1 @ 2;",
                "int a = 0x;",
                "int a = 0b;",
                "int a = 1_000_;",
                "int a = 08;",
                "char c = '';",
                "char c = 'ab';",
                "char c = '\\q';"
        };
        for (String input : lexicalBadInputs) {
            DiagnosticCollector diag = new DiagnosticCollector();
            assertThrows(LexicalException.class, () -> lexer.tokenize(input, diag), () -> "Expected lex fail: " + input);
            assertTrue(diag.hasErrors());
        }
    }

    @Test
    void rejectsMalformedSyntaxWithoutHangingOrCrashing() {
        String[] syntaxBadInputs = {
                "int a = 1",
                "int a = (1 + 2;",
                "int ;",
                "int a = ;",
                "a = + * 2;",
                "int a = 1 + 2 );"
        };
        for (String input : syntaxBadInputs) {
            CompilationResult res = pipeline.compile(input);
            assertFalse(res.success(), () -> "Expected syntax fail: " + input);
            assertEquals(CompilationStage.SYNTAX_ANALYSIS, res.failedStage().orElseThrow());
            assertTrue(res.assembly().isEmpty());
        }
    }

    @Test
    void handlesDeepUnaryChainsAndRejectsPathologicalNestingWithoutStackOverflow() {
        String validDeep = "int x = " + "- ".repeat(200) + "42;";
        CompilationUnit unit = parser.parse(lexer.tokenizeToStream(validDeep), new DiagnosticCollector());
        assertEquals(1, unit.statements().size());
        CompilationResult ok = pipeline.compile(validDeep);
        assertTrue(ok.success(), () -> ok.formatDiagnostics(validDeep));

        String extremeUnary = "int y = " + "- ".repeat(2500) + "42;";
        CompilationResult bounded = pipeline.compile(extremeUnary);
        assertFalse(bounded.success());
        assertEquals(CompilationStage.SYNTAX_ANALYSIS, bounded.failedStage().orElseThrow());
        assertEquals(DiagnosticCode.SYN_INVALID_EXPRESSION, bounded.diagnostics().get(0).code());

        String extremeParens = "int z = " + "(".repeat(700) + "1" + ")".repeat(700) + ";";
        CompilationResult boundedParens = pipeline.compile(extremeParens);
        assertFalse(boundedParens.success());
        assertEquals(DiagnosticCode.SYN_INVALID_EXPRESSION, boundedParens.diagnostics().get(0).code());
    }

    @Test
    void preservesJavaPrecedenceAssociativityAndAllCharEscapes() {
        String exprSource = "int r = 1 | 2 ^ 3 & 4 << 1 + 2 * 3 - 4 / 2 % 2;";
        CompilationUnit unit = parser.parse(lexer.tokenizeToStream(exprSource), new DiagnosticCollector());
        VariableDeclarationNode decl = (VariableDeclarationNode) unit.statements().get(0);
        BinaryExpressionNode root = (BinaryExpressionNode) decl.initializer().orElseThrow();
        assertEquals("|", root.operator().lexeme());

        String escapes = """
                char c1 = '\\n';
                char c2 = '\\r';
                char c3 = '\\t';
                char c4 = '\\b';
                char c5 = '\\f';
                char c6 = '\\s';
                char c7 = '\\'';
                char c8 = '\\"';
                char c9 = '\\\\';
                char c10 = '\\101';
                char c11 = '\\u0042';
                char c12 = '\\uuuu0043';
                """;
        CompilationResult res = pipeline.compile(escapes);
        assertTrue(res.success(), () -> res.formatDiagnostics(escapes));
        var typed = res.semanticResult().orElseThrow().typedAst();
        var stmts = res.ast().orElseThrow().statements();
        assertEquals(65, typed.constantOf(((VariableDeclarationNode) stmts.get(9)).initializer().orElseThrow()).orElseThrow().intValue());
        assertEquals(66, typed.constantOf(((VariableDeclarationNode) stmts.get(10)).initializer().orElseThrow()).orElseThrow().intValue());
        assertEquals(67, typed.constantOf(((VariableDeclarationNode) stmts.get(11)).initializer().orElseThrow()).orElseThrow().intValue());

        CompilationResult unsupportedOp = pipeline.compile("int a = 1; int b = a += 2;");
        assertFalse(unsupportedOp.success());
        assertEquals(DiagnosticCode.SYN_EXPECTED_TOKEN_MISSING, unsupportedOp.diagnostics().get(0).code());
    }
}
