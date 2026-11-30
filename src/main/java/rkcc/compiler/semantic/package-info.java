/**
 * Semantic analysis, symbol resolution, and typed AST production.
 *
 * <p><strong>Owner:</strong> Janesh.</p>
 *
 * <p>The initial integral semantic engine is implemented through
 * {@link rkcc.compiler.semantic.SemanticAnalyzer}, typing rules in
 * {@link rkcc.compiler.semantic.TypeChecker}, nested scopes in
 * {@link rkcc.compiler.semantic.SymbolTable}, and a parser-neutral
 * {@link rkcc.compiler.semantic.SemanticNode} model. A parser-specific
 * {@link rkcc.compiler.semantic.SemanticAstAdapter} bridges concrete AST nodes
 * into that model without coupling this package to unfinished parser classes.</p>
 */
package rkcc.compiler.semantic;
