/**
 * End-to-end compiler pipeline orchestration, AST-to-semantic bridging, stage
 * JSON visualization export, and command-line interface.
 *
 * <p><strong>Owner:</strong> Krishna</p>
 *
 * <p><strong>Status:</strong> Integrated — connects {@code Lexer}, {@code TokenStream},
 * {@code Parser} (with {@code TypeRegistry} / {@code IntegralTypeParser}),
 * {@code AstSemanticAdapter}, {@code SemanticAnalyzer}, and {@code X86AssemblyGenerator}
 * via {@link rkcc.compiler.integration.CompilerPipeline} and
 * {@link rkcc.compiler.integration.CompilerCli}.</p>
 */
package rkcc.compiler.integration;
