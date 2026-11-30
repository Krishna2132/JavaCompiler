package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.types.TypeDescriptor;

/**
 * An untyped statement in the syntax tree.
 */
public interface Statement extends AstNode {

    @Override
    default Optional<TypeDescriptor> typeDescriptor() {
        return Optional.empty();
    }
}
