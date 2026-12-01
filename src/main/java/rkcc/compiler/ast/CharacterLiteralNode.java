package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.diagnostics.SourceLocation;

/**
 * A character literal preserving its original source lexeme for semantic analysis.
 *
 * @param lexeme exact literal spelling including surrounding quotes (for example, {@code 'A'})
 * @param sourceLocation location of the literal
 */
public record CharacterLiteralNode(String lexeme, SourceLocation sourceLocation) implements Expression {

    public CharacterLiteralNode {
        if (lexeme == null || lexeme.isBlank()) {
            throw new IllegalArgumentException("lexeme must not be null or blank");
        }
        if (sourceLocation == null) {
            throw new IllegalArgumentException("sourceLocation must not be null");
        }
    }

    @Override
    public String nodeKind() {
        return "CharacterLiteral";
    }

    @Override
    public Optional<SourceLocation> location() {
        return Optional.of(sourceLocation);
    }
}
