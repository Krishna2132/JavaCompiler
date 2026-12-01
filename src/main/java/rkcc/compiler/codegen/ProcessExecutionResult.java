package rkcc.compiler.codegen;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * Immutable result of a single controlled native process execution.
 */
public record ProcessExecutionResult(
        int exitCode,
        String stdout,
        String stderr,
        Duration duration,
        boolean timedOut,
        List<String> command) {

    public ProcessExecutionResult {
        stdout = stdout == null ? "" : stdout;
        stderr = stderr == null ? "" : stderr;
        duration = Objects.requireNonNull(duration, "duration");
        command = List.copyOf(Objects.requireNonNull(command, "command"));
    }

    public boolean succeeded() {
        return !timedOut && exitCode == 0;
    }
}
