package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.lexer.Token;
import rkcc.compiler.lexer.TokenType;

/**
 * A prefix unary arithmetic or bitwise expression.
 *
 * @param operator source token for the unary operator
 * @param operand operand expression
 * @param sourceLocation location of the unary operator
 */
public record UnaryExpressionNode(
        Token operator,
        Expression operand,
        SourceLocation sourceLocation) implements Expression {

    public UnaryExpressionNode {
        if (operator == null || !isUnaryOperator(operator.type())) {
            throw new IllegalArgumentException("operator must be a unary plus, minus, or bitwise complement token");
        }
        if (operand == null) {
            throw new IllegalArgumentException("operand must not be null");
        }
        if (sourceLocation == null) {
            throw new IllegalArgumentException("sourceLocation must not be null");
        }
    }

    @Override
    public String nodeKind() {
        return "UnaryExpression";
    }

    @Override
    public Optional<SourceLocation> location() {
        return Optional.of(sourceLocation);
    }

    private static boolean isUnaryOperator(TokenType type) {
        return type == TokenType.PLUS
                || type == TokenType.MINUS
                || type == TokenType.BITWISE_COMPLEMENT;
    }
}
