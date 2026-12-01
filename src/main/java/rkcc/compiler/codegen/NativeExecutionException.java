package rkcc.compiler.codegen;

/**
 * Exception thrown when native toolchain detection, assembly, linking, or
 * execution fails or cannot run in the host environment.
 */
public class NativeExecutionException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NativeExecutionException(String message) {
        super(message);
    }

    public NativeExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
