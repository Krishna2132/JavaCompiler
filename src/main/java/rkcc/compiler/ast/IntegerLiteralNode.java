package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.diagnostics.SourceLocation;

/**
 * An integer literal preserving its original source lexeme for semantic analysis.
 *
 * @param lexeme exact literal spelling from the source
 * @param sourceLocation location of the literal
 */
public record IntegerLiteralNode(String lexeme, SourceLocation sourceLocation) implements Expression {

    public IntegerLiteralNode {
        if (lexeme == null || lexeme.isBlank()) {
            throw new IllegalArgumentException("lexeme must not be null or blank");
        }
        if (sourceLocation == null) {
            throw new IllegalArgumentException("sourceLocation must not be null");
        }
    }

    @Override
    public String nodeKind() {
        return "IntegerLiteral";
    }

    @Override
    public Optional<SourceLocation> location() {
        return Optional.of(sourceLocation);
    }
}
