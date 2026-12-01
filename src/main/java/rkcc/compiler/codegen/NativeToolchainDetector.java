package rkcc.compiler.codegen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Detects whether a Linux x86-64 NASM + GNU {@code ld} execution environment is
 * available directly on Linux or via Windows Subsystem for Linux (WSL).
 */
public final class NativeToolchainDetector {

    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(5);

    /**
     * Inspects the current host environment for Linux x86-64 assembly and execution tools.
     *
     * @return structured availability summary with missing prerequisites and exact setup commands
     */
    public ToolchainAvailability detect() {
        String osName = System.getProperty("os.name", "unknown");
        boolean windows = osName.toLowerCase(Locale.ROOT).contains("win");
        if (windows) {
            return detectViaWsl(osName);
        }
        return detectDirectLinux(osName);
    }

    private ToolchainAvailability detectDirectLinux(String osName) {
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        boolean isLinux = osName.toLowerCase(Locale.ROOT).contains("linux");
        boolean isX64 = arch.contains("amd64") || arch.contains("x86_64");
        if (!isLinux || !isX64) {
            return new ToolchainAvailability(
                    false,
                    osName,
                    ToolchainAvailability.ToolchainMode.UNAVAILABLE,
                    Optional.empty(),
                    Optional.empty(),
                    "Linux x86-64 ELF64 execution is unavailable on " + osName + " (" + arch + ").",
                    List.of("linux-x86_64 host/kernel"),
                    List.of("Run in a Linux x86-64 environment with nasm and binutils (ld) installed."));
        }

        Optional<String> nasmVer = probeVersion(List.of("nasm", "-v"));
        Optional<String> ldVer = probeVersion(List.of("ld", "--version"));
        List<String> missing = new ArrayList<>();
        if (nasmVer.isEmpty()) {
            missing.add("nasm");
        }
        if (ldVer.isEmpty()) {
            missing.add("binutils (ld)");
        }
        if (!missing.isEmpty()) {
            return new ToolchainAvailability(
                    false,
                    osName,
                    ToolchainAvailability.ToolchainMode.UNAVAILABLE,
                    nasmVer,
                    ldVer,
                    "Missing native Linux tools: " + String.join(", ", missing),
                    missing,
                    List.of("sudo apt update", "sudo apt install -y nasm binutils gcc gdb"));
        }

        return new ToolchainAvailability(
                true,
                osName,
                ToolchainAvailability.ToolchainMode.DIRECT_LINUX,
                nasmVer,
                ldVer,
                "Direct Linux x86-64 toolchain available (" + nasmVer.get() + ", " + ldVer.get() + ").",
                List.of(),
                List.of());
    }

    private ToolchainAvailability detectViaWsl(String osName) {
        Optional<String> wslStatus = probeVersion(List.of("wsl", "--status"));
        if (wslStatus.isEmpty()) {
            return new ToolchainAvailability(
                    false,
                    osName,
                    ToolchainAvailability.ToolchainMode.UNAVAILABLE,
                    Optional.empty(),
                    Optional.empty(),
                    "WSL is not installed on " + osName + "; Linux x86-64 NASM ELF64 execution is blocked.",
                    List.of("WSL (Ubuntu)", "nasm", "binutils (ld)"),
                    List.of(
                            "wsl --install -d Ubuntu",
                            "sudo apt update",
                            "sudo apt install -y nasm binutils gcc gdb"));
        }

        Optional<String> nasmVer = probeVersion(List.of("wsl", "-e", "nasm", "-v"));
        Optional<String> ldVer = probeVersion(List.of("wsl", "-e", "ld", "--version"));
        List<String> missing = new ArrayList<>();
        if (nasmVer.isEmpty()) {
            missing.add("nasm (inside WSL)");
        }
        if (ldVer.isEmpty()) {
            missing.add("binutils/ld (inside WSL)");
        }
        if (!missing.isEmpty()) {
            return new ToolchainAvailability(
                    false,
                    osName,
                    ToolchainAvailability.ToolchainMode.UNAVAILABLE,
                    nasmVer,
                    ldVer,
                    "WSL detected, but missing Linux tools: " + String.join(", ", missing),
                    missing,
                    List.of("sudo apt update", "sudo apt install -y nasm binutils gcc gdb"));
        }

        return new ToolchainAvailability(
                true,
                osName,
                ToolchainAvailability.ToolchainMode.WSL_LINUX,
                nasmVer,
                ldVer,
                "WSL Linux x86-64 toolchain available (" + nasmVer.get() + ", " + ldVer.get() + ").",
                List.of(),
                List.of());
    }

    /**
     * Converts a Windows host path into a {@code /mnt/<drive>/...} WSL path when
     * targeting {@link ToolchainAvailability.ToolchainMode#WSL_LINUX}.
     */
    public static String toExecutionPath(Path path, ToolchainAvailability.ToolchainMode mode) {
        String normalized = path.toAbsolutePath().normalize().toString();
        if (mode != ToolchainAvailability.ToolchainMode.WSL_LINUX) {
            return normalized;
        }
        String forward = normalized.replace('\\', '/');
        if (forward.length() >= 2 && forward.charAt(1) == ':' && Character.isLetter(forward.charAt(0))) {
            char drive = Character.toLowerCase(forward.charAt(0));
            return "/mnt/" + drive + forward.substring(2);
        }
        return forward;
    }

    private Optional<String> probeVersion(List<String> command) {
        try {
            Process proc = new ProcessBuilder(command).redirectErrorStream(true).start();
            boolean finished = proc.waitFor(PROBE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                proc.destroyForcibly();
                return Optional.empty();
            }
            if (proc.exitValue() != 0) {
                return Optional.empty();
            }
            String raw = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                    .replace("\u0000", "")
                    .trim();
            if (raw.isEmpty()) {
                return Optional.of("installed");
            }
            int nl = raw.indexOf('\n');
            return Optional.of((nl >= 0 ? raw.substring(0, nl) : raw).trim());
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return Optional.empty();
        }
    }
}
