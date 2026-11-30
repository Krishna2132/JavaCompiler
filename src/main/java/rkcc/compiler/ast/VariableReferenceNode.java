package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.diagnostics.SourceLocation;

/**
 * A reference to a variable by name.
 *
 * @param name referenced variable name
 * @param sourceLocation location of the identifier
 */
public record VariableReferenceNode(String name, SourceLocation sourceLocation) implements Expression {

    public VariableReferenceNode {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be null or blank");
        }
        if (sourceLocation == null) {
            throw new IllegalArgumentException("sourceLocation must not be null");
        }
    }

    @Override
    public String nodeKind() {
        return "VariableReference";
    }

    @Override
    public Optional<SourceLocation> location() {
        return Optional.of(sourceLocation);
    }
}
