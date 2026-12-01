package rkcc.compiler.integration;

import rkcc.compiler.codegen.X86AssemblyGenerator;

/**
 * Immutable request describing a source compilation invocation.
 *
 * @param sourceName logical source filename or label (used in diagnostics and exports)
 * @param sourceCode non-null Java source text
 * @param generateAssembly whether to execute backend x86 assembly generation after semantic validation
 * @param targetArchitecture target backend identifier (defaults to {@link X86AssemblyGenerator#TARGET_NAME})
 */
public record CompilationRequest(
        String sourceName,
        String sourceCode,
        boolean generateAssembly,
        String targetArchitecture) {

    public CompilationRequest {
        if (sourceName == null || sourceName.isBlank()) {
            throw new IllegalArgumentException("sourceName must not be null or blank");
        }
        if (sourceCode == null) {
            throw new IllegalArgumentException("sourceCode must not be null");
        }
        if (targetArchitecture == null || targetArchitecture.isBlank()) {
            throw new IllegalArgumentException("targetArchitecture must not be null or blank");
        }
        sourceName = sourceName.trim();
        targetArchitecture = targetArchitecture.trim();
    }

    /**
     * Creates a full compilation request for inline source code using {@code "<memory>"}.
     */
    public static CompilationRequest of(String sourceCode) {
        return of("<memory>", sourceCode);
    }

    /**
     * Creates a full compilation request for the named source input.
     */
    public static CompilationRequest of(String sourceName, String sourceCode) {
        return new CompilationRequest(sourceName, sourceCode, true, X86AssemblyGenerator.TARGET_NAME);
    }
}
