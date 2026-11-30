package rkcc.compiler.ast;

import java.util.List;
import java.util.Optional;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.types.TypeDescriptor;

/**
 * Root of a parsed source unit.
 *
 * @param statements parsed statements in source order
 * @param sourceLocation location of the first statement, or EOF for an empty unit
 */
public record CompilationUnit(List<Statement> statements, SourceLocation sourceLocation) implements AstNode {

    public CompilationUnit {
        if (statements == null) {
            throw new IllegalArgumentException("statements must not be null");
        }
        statements = List.copyOf(statements);
        if (sourceLocation == null) {
            throw new IllegalArgumentException("sourceLocation must not be null");
        }
    }

    @Override
    public String nodeKind() {
        return "CompilationUnit";
    }

    @Override
    public Optional<TypeDescriptor> typeDescriptor() {
        return Optional.empty();
    }

    @Override
    public Optional<SourceLocation> location() {
        return Optional.of(sourceLocation);
    }
}
