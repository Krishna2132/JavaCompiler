package rkcc.compiler.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import rkcc.compiler.ast.AssignmentNode;
import rkcc.compiler.ast.BinaryExpressionNode;
import rkcc.compiler.ast.CompilationUnit;
import rkcc.compiler.ast.Expression;
import rkcc.compiler.ast.IntegerLiteralNode;
import rkcc.compiler.ast.Statement;
import rkcc.compiler.ast.UnaryExpressionNode;
import rkcc.compiler.ast.VariableDeclarationNode;
import rkcc.compiler.ast.VariableReferenceNode;
import rkcc.compiler.diagnostics.CompilerException;
import rkcc.compiler.diagnostics.Diagnostic;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.diagnostics.DiagnosticCollector;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.lexer.Token;
import rkcc.compiler.lexer.TokenStream;
import rkcc.compiler.lexer.TokenType;

/**
 * Recursive-descent parser for integer declarations, assignments, and expressions.
 *
 * <p>The parser consumes an existing {@link TokenStream}, reports source syntax
 * errors to the supplied {@link DiagnosticCollector}, and throws
 * {@link CompilerException} on the first invalid construct.</p>
 */
public final class Parser {

    /**
     * Parses statements through EOF.
     *
     * @param tokens EOF-terminated token stream
     * @param diagnostics collector that receives a syntax diagnostic before an error is thrown
     * @return the parsed compilation unit
     * @throws IllegalArgumentException if either argument is null
     * @throws CompilerException if the stream contains invalid syntax
     */
    public CompilationUnit parse(TokenStream tokens, DiagnosticCollector diagnostics) {
        if (tokens == null) {
            throw new IllegalArgumentException("tokens must not be null");
        }
        if (diagnostics == null) {
            throw new IllegalArgumentException("diagnostics must not be null");
        }
        return new ParseSession(tokens, diagnostics).parseCompilationUnit();
    }

    private static final class ParseSession {
        private final TokenStream tokens;
        private final DiagnosticCollector diagnostics;

        private ParseSession(TokenStream tokens, DiagnosticCollector diagnostics) {
            this.tokens = tokens;
            this.diagnostics = diagnostics;
        }

        private CompilationUnit parseCompilationUnit() {
            List<Statement> statements = new ArrayList<>();
            SourceLocation start = tokens.peek().location();
            while (!tokens.isAtEnd()) {
                statements.add(parseStatement());
            }
            if (!statements.isEmpty()) {
                start = statements.get(0).location().orElse(start);
            }
            return new CompilationUnit(statements, start);
        }

        private Statement parseStatement() {
            if (tokens.check(TokenType.INT)) {
                return parseVariableDeclaration();
            }
            if (tokens.check(TokenType.IDENTIFIER) && tokens.peek(1).is(TokenType.ASSIGN)) {
                return parseAssignment();
            }
            throw syntaxError(
                    DiagnosticCode.SYN_UNEXPECTED_TOKEN,
                    "Expected an 'int' declaration or an assignment, but found " + describe(tokens.peek()),
                    tokens.peek().location());
        }

        private VariableDeclarationNode parseVariableDeclaration() {
            Token typeToken = tokens.advance();
            Token name = expect(TokenType.IDENTIFIER, "Expected a variable name after 'int'");
            var initializer = tokens.match(TokenType.ASSIGN)
                    ? Optional.of(parseExpression())
                    : Optional.<Expression>empty();
            expect(
                    TokenType.SEMICOLON,
                    DiagnosticCode.SYN_EXPECTED_TOKEN_MISSING,
                    "Expected ';' after variable declaration");
            return new VariableDeclarationNode("int", name.lexeme(), initializer, typeToken.location());
        }

        private AssignmentNode parseAssignment() {
            Token name = tokens.advance();
            expect(TokenType.ASSIGN, DiagnosticCode.SYN_UNEXPECTED_TOKEN, "Expected '=' after assignment target");
            Expression value = parseExpression();
            expect(TokenType.SEMICOLON, DiagnosticCode.SYN_EXPECTED_TOKEN_MISSING, "Expected ';' after assignment");
            return new AssignmentNode(name.lexeme(), value, name.location());
        }

        private Expression parseExpression() {
            return parseBitwiseOr();
        }

        private Expression parseBitwiseOr() {
            Expression expression = parseBitwiseXor();
            while (tokens.check(TokenType.BITWISE_OR)) {
                Token operator = tokens.advance();
                expression = binary(expression, operator, parseBitwiseXor());
            }
            return expression;
        }

        private Expression parseBitwiseXor() {
            Expression expression = parseBitwiseAnd();
            while (tokens.check(TokenType.BITWISE_XOR)) {
                Token operator = tokens.advance();
                expression = binary(expression, operator, parseBitwiseAnd());
            }
            return expression;
        }

        private Expression parseBitwiseAnd() {
            Expression expression = parseShift();
            while (tokens.check(TokenType.BITWISE_AND)) {
                Token operator = tokens.advance();
                expression = binary(expression, operator, parseShift());
            }
            return expression;
        }

        private Expression parseShift() {
            Expression expression = parseAdditive();
            while (tokens.check(TokenType.LEFT_SHIFT)
                    || tokens.check(TokenType.RIGHT_SHIFT)
                    || tokens.check(TokenType.UNSIGNED_RIGHT_SHIFT)) {
                Token operator = tokens.advance();
                expression = binary(expression, operator, parseAdditive());
            }
            return expression;
        }

        private Expression parseAdditive() {
            Expression expression = parseMultiplicative();
            while (tokens.check(TokenType.PLUS) || tokens.check(TokenType.MINUS)) {
                Token operator = tokens.advance();
                expression = binary(expression, operator, parseMultiplicative());
            }
            return expression;
        }

        private Expression parseMultiplicative() {
            Expression expression = parseUnary();
            while (tokens.check(TokenType.STAR)
                    || tokens.check(TokenType.SLASH)
                    || tokens.check(TokenType.PERCENT)) {
                Token operator = tokens.advance();
                expression = binary(expression, operator, parseUnary());
            }
            return expression;
        }

        private Expression parseUnary() {
            if (tokens.check(TokenType.PLUS)
                    || tokens.check(TokenType.MINUS)
                    || tokens.check(TokenType.BITWISE_COMPLEMENT)) {
                Token operator = tokens.advance();
                return new UnaryExpressionNode(operator, parseUnary(), operator.location());
            }
            return parsePrimary();
        }

        private Expression parsePrimary() {
            if (tokens.check(TokenType.INTEGER_LITERAL)) {
                Token literal = tokens.advance();
                return new IntegerLiteralNode(literal.lexeme(), literal.location());
            }
            if (tokens.check(TokenType.IDENTIFIER)) {
                Token identifier = tokens.advance();
                return new VariableReferenceNode(identifier.lexeme(), identifier.location());
            }
            if (tokens.match(TokenType.LEFT_PAREN)) {
                Token leftParen = tokens.previous();
                Expression expression = parseExpression();
                expect(
                        TokenType.RIGHT_PAREN,
                        DiagnosticCode.SYN_EXPECTED_TOKEN_MISSING,
                        "Expected ')' to close the parenthesized expression opened at "
                                + leftParen.location().formatCompact());
                return expression;
            }

            Token actual = tokens.peek();
            DiagnosticCode code = actual.is(TokenType.EOF)
                    ? DiagnosticCode.SYN_UNEXPECTED_END_OF_INPUT
                    : DiagnosticCode.SYN_INVALID_EXPRESSION;
            throw syntaxError(
                    code,
                    "Expected an integer literal, variable name, unary operator, or '('; found "
                            + describe(actual),
                    actual.location());
        }

        private Expression binary(Expression left, Token operator, Expression right) {
            return new BinaryExpressionNode(
                    left,
                    operator,
                    right,
                    left.location().orElse(operator.location()));
        }

        private Token expect(TokenType type, String message) {
            return expect(type, DiagnosticCode.SYN_UNEXPECTED_TOKEN, message);
        }

        private Token expect(TokenType type, DiagnosticCode code, String message) {
            if (tokens.check(type)) {
                return tokens.advance();
            }
            Token actual = tokens.peek();
            DiagnosticCode actualCode = actual.is(TokenType.EOF)
                    && code == DiagnosticCode.SYN_UNEXPECTED_TOKEN
                    ? DiagnosticCode.SYN_UNEXPECTED_END_OF_INPUT
                    : code;
            throw syntaxError(actualCode, message + "; found " + describe(actual), actual.location());
        }

        private CompilerException syntaxError(
                DiagnosticCode code,
                String message,
                SourceLocation location) {
            CompilerException exception = new CompilerException(Diagnostic.error(code, message, location));
            diagnostics.report(exception.getDiagnostic());
            return exception;
        }

        private static String describe(Token token) {
            String lexeme = token.is(TokenType.EOF) ? "<EOF>" : "'" + token.lexeme() + "'";
            return token.type() + " " + lexeme + " at " + token.location().formatCompact();
        }
    }
}
