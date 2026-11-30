package rkcc.compiler.codegen;

import rkcc.compiler.diagnostics.CompilerException;
import rkcc.compiler.diagnostics.Diagnostic;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.diagnostics.SourceLocation;

/** Code-generation exception wrapping a structured {@link Diagnostic}. */
public class AssemblyException extends CompilerException {
    private static final long serialVersionUID = 1L;

    public AssemblyException(String message) {
        super(Diagnostic.error(DiagnosticCode.GEN_UNSUPPORTED_OPERATION, message, null));
    }

    public AssemblyException(String message, Throwable cause) {
        super(Diagnostic.error(DiagnosticCode.GEN_UNSUPPORTED_OPERATION, message, null), cause);
    }

    public AssemblyException(DiagnosticCode code, String message, SourceLocation location) {
        super(Diagnostic.error(code, message, location));
    }
}
