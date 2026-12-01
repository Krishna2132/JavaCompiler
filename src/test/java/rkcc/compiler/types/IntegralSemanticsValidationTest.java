package rkcc.compiler.types;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import rkcc.compiler.ast.VariableDeclarationNode;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.integration.CompilationResult;
import rkcc.compiler.integration.CompilationStage;
import rkcc.compiler.integration.CompilerPipeline;

/**
 * Exhaustive JLS integral boundary and type-rule verification across
 * {@code byte}, {@code short}, {@code char}, {@code int}, and {@code long}.
 */
class IntegralSemanticsValidationTest {

    private final CompilerPipeline pipeline = new CompilerPipeline();

    @Test
    void validatesByteBoundariesAndConstantNarrowing() {
        CompilationResult valid = pipeline.compile("""
                byte minB = -128;
                byte maxB = 127;
                byte foldedOk = 100 + 27;
                byte fromChar = 'Z';
                """);
        assertTrue(valid.success(), () -> valid.formatDiagnostics(""));

        CompilationResult over = pipeline.compile("byte b = 128;");
        assertFalse(over.success());
        assertEquals(CompilationStage.SEMANTIC_ANALYSIS, over.failedStage().orElseThrow());
        assertEquals(DiagnosticCode.TYP_INVALID_CONVERSION, over.diagnostics().get(0).code());

        CompilationResult under = pipeline.compile("byte b = -129;");
        assertFalse(under.success());
        assertEquals(DiagnosticCode.TYP_INVALID_CONVERSION, under.diagnostics().get(0).code());

        CompilationResult nonConst = pipeline.compile("int x = 1; byte b = x;");
        assertFalse(nonConst.success());
        assertEquals(DiagnosticCode.TYP_INVALID_CONVERSION, nonConst.diagnostics().get(0).code());
    }

    @Test
    void validatesShortBoundariesAndWidening() {
        CompilationResult valid = pipeline.compile("""
                byte b = -10;
                short minS = -32768;
                short maxS = 32767;
                short widened = b;
                short foldedOk = 30000 + 2767;
                """);
        assertTrue(valid.success(), () -> valid.formatDiagnostics(""));

        assertFalse(pipeline.compile("short s = 32768;").success());
        assertFalse(pipeline.compile("short s = -32769;").success());

        // char cannot implicitly widen to short (unsigned 0..65535 vs signed -32768..32767)
        CompilationResult charVarToShort = pipeline.compile("char c = 'A'; short s = c;");
        assertFalse(charVarToShort.success());
    }

    @Test
    void validatesUnsignedCharBoundariesAndUnicodeEscapes() {
        CompilationResult valid = pipeline.compile("""
                char cMin = '\\0';
                char cMax = '\\uffff';
                char cNumMax = 65535;
                char multiU = '\\uuuu0041';
                int widened = cMax;
                long widenedL = cMax;
                """);
        assertTrue(valid.success(), () -> valid.formatDiagnostics(""));

        var unit = valid.ast().orElseThrow();
        var typedAst = valid.semanticResult().orElseThrow().typedAst();
        var cMaxInit = ((VariableDeclarationNode) unit.statements().get(1)).initializer().orElseThrow();
        assertEquals(BigInteger.valueOf(65535), typedAst.constantOf(cMaxInit).orElseThrow());

        var multiUInit = ((VariableDeclarationNode) unit.statements().get(3)).initializer().orElseThrow();
        assertEquals(BigInteger.valueOf('A'), typedAst.constantOf(multiUInit).orElseThrow());
        assertFalse(valid.semanticResult().orElseThrow().visibleSymbols().get("cMax").type().isSigned());

        // char must not accept negative constants
        assertFalse(pipeline.compile("char bad = -1;").success());
        assertFalse(pipeline.compile("char bad = 65536;").success());
        // short/byte variables cannot implicitly convert to char
        assertFalse(pipeline.compile("short s = 65; char c = s;").success());
        assertFalse(pipeline.compile("byte b = 65; char c = b;").success());
    }

    @Test
    void validatesIntBoundariesUnderscoredMinAndOverflow() {
        CompilationResult valid = pipeline.compile("""
                int minI = -2147483648;
                int minUnderscore = -2_147_483_648;
                int maxI = 2147483647;
                int hexMin = 0x80000000;
                int overflow = 2147483647 + 1;
                int underflow = -2147483648 - 1;
                """);
        assertTrue(valid.success(), () -> valid.formatDiagnostics(""));

        var unit = valid.ast().orElseThrow();
        var typed = valid.semanticResult().orElseThrow().typedAst();
        var overflowInit = ((VariableDeclarationNode) unit.statements().get(4)).initializer().orElseThrow();
        var underflowInit = ((VariableDeclarationNode) unit.statements().get(5)).initializer().orElseThrow();
        assertEquals(BigInteger.valueOf(Integer.MIN_VALUE), typed.constantOf(overflowInit).orElseThrow());
        assertEquals(BigInteger.valueOf(Integer.MAX_VALUE), typed.constantOf(underflowInit).orElseThrow());

        assertFalse(pipeline.compile("int tooBig = 2147483648;").success());
        assertFalse(pipeline.compile("int badPos = +2147483648;").success());
        assertFalse(pipeline.compile("int badUnder = -_2147483648;").success());
    }

    @Test
    void validatesLongBoundariesUnderscoredMinAndPromotion() {
        CompilationResult valid = pipeline.compile("""
                long minL = -9223372036854775808L;
                long minUnderscore = -9_223_372_036_854_775_808L;
                long maxL = 9223372036854775807L;
                int i = 100;
                long promoted = i + 5000000000L;
                long overflow = 9223372036854775807L + 1L;
                """);
        assertTrue(valid.success(), () -> valid.formatDiagnostics(""));

        var unit = valid.ast().orElseThrow();
        var typed = valid.semanticResult().orElseThrow().typedAst();
        var overflowInit = ((VariableDeclarationNode) unit.statements().get(5)).initializer().orElseThrow();
        assertEquals(BigInteger.valueOf(Long.MIN_VALUE), typed.constantOf(overflowInit).orElseThrow());

        assertFalse(pipeline.compile("long tooBig = 9223372036854775808L;").success());
        assertFalse(pipeline.compile("int narrowed = 10L;").success());
    }
}
