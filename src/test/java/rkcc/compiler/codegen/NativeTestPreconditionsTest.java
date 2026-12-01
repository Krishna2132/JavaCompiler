package rkcc.compiler.codegen;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;
import org.opentest4j.TestAbortedException;
import rkcc.compiler.codegen.ToolchainAvailability.ToolchainMode;

/**
 * Verifies {@link NativeTestPreconditions} fails loudly in strict CI mode and
 * skips cleanly when native execution is optional on a workstation.
 */
class NativeTestPreconditionsTest {

    @Test
    void detectsStrictModeFromPropertyOrEnv() {
        assertTrue(NativeTestPreconditions.isStrictMode("true", null));
        assertTrue(NativeTestPreconditions.isStrictMode(null, "TRUE"));
        assertFalse(NativeTestPreconditions.isStrictMode("false", "false"));
        assertFalse(NativeTestPreconditions.isStrictMode(null, null));
    }

    @Test
    void failsInStrictModeAndSkipsInStandardModeWhenToolchainMissing() {
        ToolchainAvailability missing = new ToolchainAvailability(
                false,
                "Linux",
                ToolchainMode.UNAVAILABLE,
                Optional.empty(),
                Optional.empty(),
                "nasm missing",
                List.of("nasm"),
                List.of("sudo apt install -y nasm binutils"));

        assertThrows(AssertionFailedError.class,
                () -> NativeTestPreconditions.requireOrAssume(missing, true));
        assertThrows(TestAbortedException.class,
                () -> NativeTestPreconditions.requireOrAssume(missing, false));
    }

    @Test
    void passesBothModesWhenToolchainAvailable() {
        ToolchainAvailability ready = new ToolchainAvailability(
                true,
                "Linux",
                ToolchainMode.DIRECT_LINUX,
                Optional.of("NASM 2.16"),
                Optional.of("GNU ld 2.42"),
                "ready",
                List.of(),
                List.of());

        assertDoesNotThrow(() -> NativeTestPreconditions.requireOrAssume(ready, true));
        assertDoesNotThrow(() -> NativeTestPreconditions.requireOrAssume(ready, false));
    }
}
