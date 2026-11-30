package rkcc.compiler.semantic;

import rkcc.compiler.diagnostics.CompilerException;
import rkcc.compiler.diagnostics.Diagnostic;

/** Compiler exception carrying a structured semantic or type diagnostic. */
public final class SemanticException extends CompilerException {
    private static final long serialVersionUID = 1L;
    public SemanticException(Diagnostic diagnostic) { super(diagnostic); }
    public SemanticException(Diagnostic diagnostic, Throwable cause) { super(diagnostic, cause); }
}
