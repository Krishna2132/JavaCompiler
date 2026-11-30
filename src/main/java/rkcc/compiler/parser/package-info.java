/**
 * Syntactic analysis and token-stream-to-AST transformation.
 *
 * <p><strong>Owner:</strong> Jatin</p>
 *
 * <p><strong>Responsibilities:</strong> Consumes token streams produced by
 * {@code rkcc.compiler.lexer} and builds structured AST nodes in
 * {@code rkcc.compiler.ast}. Type-specific parser delegation is future work.</p>
 *
 * <p><strong>Status:</strong> The initial integer-subset parser is implemented.
 * It reports fail-fast syntax diagnostics through the shared diagnostics API.</p>
 */
package rkcc.compiler.parser;
