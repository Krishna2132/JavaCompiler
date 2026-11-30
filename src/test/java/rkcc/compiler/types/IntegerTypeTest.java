package rkcc.compiler.types;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class IntegerTypeTest {
    @Test void exposesJavaRangesAndWidths() {
        assertEquals(BigInteger.valueOf(-128), IntegerType.BYTE.minValue());
        assertEquals(BigInteger.valueOf(127), IntegerType.BYTE.maxValue());
        assertEquals(BigInteger.valueOf(-32768), IntegerType.SHORT.minValue());
        assertEquals(BigInteger.valueOf(32767), IntegerType.SHORT.maxValue());
        assertEquals(BigInteger.ZERO, IntegerType.CHAR.minValue());
        assertEquals(BigInteger.valueOf(65535), IntegerType.CHAR.maxValue());
        assertEquals(BigInteger.valueOf(Integer.MIN_VALUE), IntegerType.INT.minValue());
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE), IntegerType.LONG.maxValue());
        assertEquals(64, IntegerType.LONG.bitWidth());
        assertFalse(IntegerType.CHAR.isSigned());
    }

    @Test void implementsWideningAndPromotion() {
        assertTrue(IntegerType.BYTE.isAssignableTo(IntegerType.LONG));
        assertTrue(IntegerType.CHAR.isAssignableTo(IntegerType.INT));
        assertFalse(IntegerType.INT.isAssignableTo(IntegerType.BYTE));
        assertEquals(IntegerType.INT, IntegerPromotion.binary(IntegerType.BYTE, IntegerType.CHAR));
        assertEquals(IntegerType.LONG, IntegerPromotion.binary(IntegerType.INT, IntegerType.LONG));
        assertEquals(IntegerType.INT, IntegerPromotion.unary(IntegerType.SHORT));
    }

    @Test void parsesIntegerLiteralsAndChecksConstantNarrowing() {
        RangeValidator validator = new RangeValidator();
        assertEquals(IntegerType.INT, validator.parseJavaIntegerLiteral("0x7fffffff").type());
        assertEquals(IntegerType.LONG, validator.parseJavaIntegerLiteral("2147483648L").type());
        assertTrue(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.BYTE, BigInteger.valueOf(100)));
        assertFalse(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.BYTE, BigInteger.valueOf(200)));
        assertTrue(TypeSystem.isAssignmentCompatible(IntegerType.CHAR, IntegerType.BYTE, BigInteger.valueOf(65)));
        assertEquals(BigInteger.valueOf(-1), validator.parseJavaIntegerLiteral("0xFFFFFFFF").value());
    }

    @Test void explicitCastsUseJavaLowOrderBits() {
        TypeConverter converter = new TypeConverter();
        assertEquals(BigInteger.valueOf(-126),
                converter.explicitCast(BigInteger.valueOf(130), IntegerType.BYTE));
        assertEquals(BigInteger.valueOf(65535),
                converter.explicitCast(BigInteger.valueOf(-1), IntegerType.CHAR));
    }
}
