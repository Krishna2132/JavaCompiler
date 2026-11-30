package rkcc.compiler.ast;

import java.util.Optional;
import rkcc.compiler.types.TypeDescriptor;

/**
 * An untyped expression in the syntax tree.
 */
public interface Expression extends AstNode {

    @Override
    default Optional<TypeDescriptor> typeDescriptor() {
        return Optional.empty();
    }
}
