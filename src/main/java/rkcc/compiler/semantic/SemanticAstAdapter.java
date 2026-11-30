package rkcc.compiler.semantic;

import rkcc.compiler.ast.AstNode;

/**
 * Bridge implemented alongside the parser's concrete AST. It maps Jatin's
 * node classes to the parser-neutral {@link SemanticNode} representation.
 */
@FunctionalInterface
public interface SemanticAstAdapter {
    SemanticNode adapt(AstNode root);
}
