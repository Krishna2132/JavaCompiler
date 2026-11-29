package rkcc.compiler.types;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import rkcc.compiler.types.TypeConverter.ConversionKind;

class TypeConverterTest {
    private final TypeConverter converter = new TypeConverter();
    private static BigInteger n(long v) { return BigInteger.valueOf(v); }

    @Test void classifiesImplicitConversions() {
        assertEquals(ConversionKind.IDENTITY, converter.classify(IntegerType.INT, IntegerType.INT, null));
        assertEquals(ConversionKind.WIDENING, converter.classify(IntegerType.INT, IntegerType.LONG, null));
        assertEquals(ConversionKind.CONSTANT_NARROWING, converter.classify(IntegerType.INT, IntegerType.BYTE, n(100)));
        assertThrows(IllegalArgumentException.class,
                () -> converter.classify(IntegerType.INT, IntegerType.BYTE, n(200)));
        assertThrows(IllegalArgumentException.class,
                () -> converter.classify(IntegerType.INT, IntegerType.BYTE, null));
    }

    @Test void classifiesExplicitConversions() {
        assertEquals(ConversionKind.IDENTITY, converter.classifyExplicit(IntegerType.BYTE, IntegerType.BYTE));
        assertEquals(ConversionKind.WIDENING, converter.classifyExplicit(IntegerType.BYTE, IntegerType.LONG));
        assertEquals(ConversionKind.EXPLICIT_NARROWING, converter.classifyExplicit(IntegerType.LONG, IntegerType.INT));
        assertEquals(ConversionKind.EXPLICIT_NARROWING, converter.classifyExplicit(IntegerType.CHAR, IntegerType.SHORT));
        assertEquals(ConversionKind.EXPLICIT_NARROWING, converter.classifyExplicit(IntegerType.BYTE, IntegerType.CHAR));
    }

    @Test void explicitCastsMatchRealJavaCasts() {
        long[] samples = {0, 1, -1, 127, 128, 200, 255, 256, 300, -129, 32767, 32768, 65535, 65536, 70000,
                Integer.MAX_VALUE, Integer.MIN_VALUE, 4294967296L, 10000000000L, Long.MAX_VALUE, Long.MIN_VALUE};
        for (long v : samples) {
            assertEquals(n((byte) v), converter.explicitCast(n(v), IntegerType.BYTE), "(byte) " + v);
            assertEquals(n((short) v), converter.explicitCast(n(v), IntegerType.SHORT), "(short) " + v);
            assertEquals(n((char) v), converter.explicitCast(n(v), IntegerType.CHAR), "(char) " + v);
            assertEquals(n((int) v), converter.explicitCast(n(v), IntegerType.INT), "(int) " + v);
            assertEquals(n(v), converter.explicitCast(n(v), IntegerType.LONG), "(long) " + v);
        }
    }

    @Test void assignmentConversionKeepsValue() {
        assertEquals(n(100), converter.convertAssignment(IntegerType.INT, IntegerType.BYTE, n(100), true));
        assertThrows(IllegalArgumentException.class,
                () -> converter.convertAssignment(IntegerType.INT, IntegerType.BYTE, n(100), false));
    }
}
