package rkcc.compiler.integration;

import java.util.List;
import java.util.Optional;
import rkcc.compiler.ast.CompilationUnit;
import rkcc.compiler.diagnostics.Diagnostic;
import rkcc.compiler.diagnostics.DiagnosticFormatter;
import rkcc.compiler.lexer.Token;
import rkcc.compiler.semantic.SemanticAnalysisResult;
import rkcc.compiler.semantic.SemanticNode;

/**
 * Immutable output produced by {@link CompilerPipeline}, exposing intermediate
 * stage artifacts for testing, CLI inspection, and future RKCC Studio visualization.
 *
 * @param success {@code true} if compilation completed without error diagnostics
 * @param sourceName source filename or label from the request
 * @param targetArchitecture target backend identifier
 * @param failedStage stage at which compilation halted, if unsuccessful
 * @param tokens tokens produced by {@code Lexer} (empty if lexical analysis failed)
 * @param ast parsed {@link CompilationUnit} (empty if lex/parse failed)
 * @param formattedAst indented AST dump from {@code AstFormatter} (empty if lex/parse failed)
 * @param semanticNode adapted parser-neutral {@link SemanticNode} tree (empty if not reached)
 * @param semanticResult semantic analysis output (empty if not reached)
 * @param assembly generated x86 assembly text (present only when requested and all checks succeeded)
 * @param diagnostics all diagnostics collected across executed stages
 */
public record CompilationResult(
        boolean success,
        String sourceName,
        String targetArchitecture,
        Optional<CompilationStage> failedStage,
        List<Token> tokens,
        Optional<CompilationUnit> ast,
        Optional<String> formattedAst,
        Optional<SemanticNode> semanticNode,
        Optional<SemanticAnalysisResult> semanticResult,
        Optional<String> assembly,
        List<Diagnostic> diagnostics) {

    public CompilationResult {
        if (sourceName == null || sourceName.isBlank()) {
            throw new IllegalArgumentException("sourceName must not be null or blank");
        }
        if (targetArchitecture == null || targetArchitecture.isBlank()) {
            throw new IllegalArgumentException("targetArchitecture must not be null or blank");
        }
        tokens = List.copyOf(tokens);
        diagnostics = List.copyOf(diagnostics);
    }

    /**
     * Returns {@code true} if any error-severity diagnostic was recorded.
     */
    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(d -> d.severity().isError());
    }

    /**
     * Returns {@code true} if any warning-severity diagnostic was recorded.
     */
    public boolean hasWarnings() {
        return diagnostics.stream().anyMatch(d -> d.severity().isWarning());
    }

    /**
     * Formats all collected diagnostics against {@code sourceCode} using {@link DiagnosticFormatter}.
     */
    public String formatDiagnostics(String sourceCode) {
        return new DiagnosticFormatter().formatAll(diagnostics, sourceCode);
    }
}
