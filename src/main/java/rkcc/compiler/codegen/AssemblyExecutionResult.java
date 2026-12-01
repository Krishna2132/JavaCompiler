package rkcc.compiler.codegen;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Full outcome of assembling with NASM, linking with GNU ld, and running an ELF64 executable.
 */
public record AssemblyExecutionResult(
        boolean assembled,
        boolean linked,
        boolean executed,
        ToolchainAvailability toolchain,
        Optional<ProcessExecutionResult> assembleResult,
        Optional<ProcessExecutionResult> linkResult,
        Optional<ProcessExecutionResult> runResult,
        Duration totalDuration) {

    public AssemblyExecutionResult {
        toolchain = Objects.requireNonNull(toolchain, "toolchain");
        assembleResult = assembleResult == null ? Optional.empty() : assembleResult;
        linkResult = linkResult == null ? Optional.empty() : linkResult;
        runResult = runResult == null ? Optional.empty() : runResult;
        totalDuration = Objects.requireNonNull(totalDuration, "totalDuration");
    }

    public int exitCode() {
        return runResult.map(ProcessExecutionResult::exitCode).orElse(-1);
    }

    public String stdout() {
        return runResult.map(ProcessExecutionResult::stdout).orElse("");
    }

    public String stderr() {
        return runResult.map(ProcessExecutionResult::stderr).orElse("");
    }

    public boolean succeededZeroExit() {
        return assembled && linked && executed && runResult.map(ProcessExecutionResult::succeeded).orElse(false);
    }
}
