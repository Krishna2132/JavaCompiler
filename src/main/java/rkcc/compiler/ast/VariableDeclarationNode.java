package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.diagnostics.SourceLocation;

/**
 * An {@code int} variable declaration, optionally with an initializer.
 *
 * @param typeName declared Java type name
 * @param name declared variable name
 * @param initializer optional initializer expression
 * @param sourceLocation location of the type keyword
 */
public record VariableDeclarationNode(
        String typeName,
        String name,
        Optional<Expression> initializer,
        SourceLocation sourceLocation) implements Statement {

    public VariableDeclarationNode {
        if (typeName == null || typeName.isBlank()) {
            throw new IllegalArgumentException("typeName must not be null or blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be null or blank");
        }
        if (initializer == null) {
            throw new IllegalArgumentException("initializer must not be null");
        }
        if (sourceLocation == null) {
            throw new IllegalArgumentException("sourceLocation must not be null");
        }
    }

    @Override
    public String nodeKind() {
        return "VariableDeclaration";
    }

    @Override
    public Optional<SourceLocation> location() {
        return Optional.of(sourceLocation);
    }
}
