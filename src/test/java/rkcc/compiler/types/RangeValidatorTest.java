package rkcc.compiler.types;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class RangeValidatorTest {
    private final RangeValidator validator = new RangeValidator();
    private static BigInteger n(long v) { return BigInteger.valueOf(v); }

    @Test void checksBoundariesOfEveryType() {
        assertTrue(validator.isInRange(n(127), IntegerType.BYTE));
        assertFalse(validator.isInRange(n(128), IntegerType.BYTE));
        assertTrue(validator.isInRange(n(-128), IntegerType.BYTE));
        assertFalse(validator.isInRange(n(-129), IntegerType.BYTE));
        assertTrue(validator.isInRange(n(65535), IntegerType.CHAR));
        assertFalse(validator.isInRange(n(-1), IntegerType.CHAR));
        assertFalse(validator.isInRange(null, IntegerType.INT));
        assertFalse(validator.isInRange(BigInteger.ONE.shiftLeft(63), IntegerType.LONG));
    }

    @Test void requireInRangeThrowsWithRangeInMessage() {
        validator.requireInRange(n(100), IntegerType.BYTE);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> validator.requireInRange(n(200), IntegerType.BYTE));
        assertTrue(ex.getMessage().contains("-128") && ex.getMessage().contains("127"), ex.getMessage());
    }

    @Test void parsesAllJavaIntegerLiteralForms() {
        assertEquals(n(100), validator.parseJavaIntegerLiteral("100").value());
        assertEquals(n(0), validator.parseJavaIntegerLiteral("0").value());
        assertEquals(n(15), validator.parseJavaIntegerLiteral("017").value());
        assertEquals(n(5), validator.parseJavaIntegerLiteral("0b101").value());
        assertEquals(n(255), validator.parseJavaIntegerLiteral("0XfF").value());
        assertEquals(n(1000000), validator.parseJavaIntegerLiteral("1_000_000").value());
        assertEquals(IntegerType.LONG, validator.parseJavaIntegerLiteral("5l").type());
        // hex/octal/binary literals are two's complement, decimal ones are not
        assertEquals(n(-1), validator.parseJavaIntegerLiteral("0xFFFFFFFF").value());
        assertEquals(IntegerType.INT, validator.parseJavaIntegerLiteral("0xFFFFFFFF").type());
        assertEquals(n(-1), validator.parseJavaIntegerLiteral("0xFFFFFFFFFFFFFFFFL").value());
        assertEquals(IntegerType.LONG, validator.parseJavaIntegerLiteral("0x1FFFFFFFF").type());
        assertEquals(n(Long.MAX_VALUE), validator.parseJavaIntegerLiteral("9223372036854775807L").value());
    }

    @Test void rejectsMalformedAndOutOfRangeLiterals() {
        for (String bad : new String[]{"", "  ", "2147483648", "9223372036854775808L", "09", "0x", "0xG1",
                "1_", "_1", "0x_1", "0b102", "0x1FFFFFFFFFFFFFFFF", "12abc"}) {
            assertThrows(IllegalArgumentException.class, () -> validator.parseJavaIntegerLiteral(bad), bad);
        }
        assertThrows(IllegalArgumentException.class, () -> validator.parseJavaIntegerLiteral(null));
    }
}
