package rkcc.compiler.semantic;

import java.util.List;
import java.util.Map;
import rkcc.compiler.diagnostics.Diagnostic;

/** Immutable result of semantic analysis. */
public record SemanticAnalysisResult(
        TypedAst typedAst,
        Map<String, Symbol> visibleSymbols,
        List<Diagnostic> diagnostics) {
    public SemanticAnalysisResult {
        if (typedAst == null) throw new IllegalArgumentException("typedAst must not be null");
        visibleSymbols = Map.copyOf(visibleSymbols);
        diagnostics = List.copyOf(diagnostics);
    }
    public boolean success() {
        return diagnostics.stream().noneMatch(d -> d.severity().isError());
    }
}
