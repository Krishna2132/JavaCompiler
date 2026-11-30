package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.diagnostics.SourceLocation;

/**
 * Assignment to an existing variable.
 *
 * @param variableName assignment target
 * @param value assigned expression
 * @param sourceLocation location of the target identifier
 */
public record AssignmentNode(
        String variableName,
        Expression value,
        SourceLocation sourceLocation) implements Statement {

    public AssignmentNode {
        if (variableName == null || variableName.isBlank()) {
            throw new IllegalArgumentException("variableName must not be null or blank");
        }
        if (value == null) {
            throw new IllegalArgumentException("value must not be null");
        }
        if (sourceLocation == null) {
            throw new IllegalArgumentException("sourceLocation must not be null");
        }
    }

    @Override
    public String nodeKind() {
        return "Assignment";
    }

    @Override
    public Optional<SourceLocation> location() {
        return Optional.of(sourceLocation);
    }
}
