package rkcc.compiler.codegen;

import java.time.Duration;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Controlled request for assembling, linking, and running generated Linux x86-64 NASM code.
 */
public record AssemblyExecutionRequest(
        String programName,
        String assemblySource,
        Duration toolTimeout,
        Duration executionTimeout) {

    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    public static final Duration DEFAULT_TOOL_TIMEOUT = Duration.ofSeconds(15);
    public static final Duration DEFAULT_EXECUTION_TIMEOUT = Duration.ofSeconds(10);

    public AssemblyExecutionRequest {
        if (programName == null || !SAFE_NAME.matcher(programName).matches()) {
            throw new IllegalArgumentException(
                    "programName must match " + SAFE_NAME.pattern() + ": " + programName);
        }
        if (assemblySource == null || assemblySource.isBlank()) {
            throw new IllegalArgumentException("assemblySource must not be null or blank");
        }
        toolTimeout = requirePositive(toolTimeout, "toolTimeout");
        executionTimeout = requirePositive(executionTimeout, "executionTimeout");
    }

    public AssemblyExecutionRequest(String programName, String assemblySource) {
        this(programName, assemblySource, DEFAULT_TOOL_TIMEOUT, DEFAULT_EXECUTION_TIMEOUT);
    }

    private static Duration requirePositive(Duration duration, String label) {
        Objects.requireNonNull(duration, label + " must not be null");
        if (duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException(label + " must be positive: " + duration);
        }
        return duration;
    }
}
