package rkcc.compiler.types;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class IntegerPromotionTest {
    @Test void byteShortCharAlwaysPromoteToInt() {
        for (IntegerType a : IntegerType.values()) {
            for (IntegerType b : IntegerType.values()) {
                IntegerType expected = (a == IntegerType.LONG || b == IntegerType.LONG)
                        ? IntegerType.LONG : IntegerType.INT;
                assertEquals(expected, IntegerPromotion.binary(a, b), a + " op " + b);
            }
        }
    }

    @Test void nullOperandsAreRejected() {
        assertThrows(NullPointerException.class, () -> IntegerPromotion.unary(null));
        assertThrows(NullPointerException.class, () -> IntegerPromotion.binary(null, IntegerType.INT));
        assertThrows(NullPointerException.class, () -> IntegerPromotion.shift(null));
    }
}
