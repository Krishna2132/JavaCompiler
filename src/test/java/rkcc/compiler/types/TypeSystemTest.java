package rkcc.compiler.types;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class TypeSystemTest {
    private static BigInteger n(long v) { return BigInteger.valueOf(v); }

    @Test void wideningMatchesTheJavaLanguageSpecificationTable() {
        // JLS 5.1.2: byte->short,int,long  short->int,long  char->int,long  int->long
        boolean[][] expected = {
                //            BYTE   SHORT  CHAR   INT    LONG
                /* BYTE  */ {true,  true,  false, true,  true},
                /* SHORT */ {false, true,  false, true,  true},
                /* CHAR  */ {false, false, true,  true,  true},
                /* INT   */ {false, false, false, true,  true},
                /* LONG  */ {false, false, false, false, true},
        };
        IntegerType[] order = {IntegerType.BYTE, IntegerType.SHORT, IntegerType.CHAR,
                IntegerType.INT, IntegerType.LONG};
        for (int i = 0; i < order.length; i++) {
            for (int j = 0; j < order.length; j++) {
                assertEquals(expected[i][j], TypeSystem.canWiden(order[i], order[j]),
                        order[i] + " -> " + order[j]);
            }
        }
    }

    @Test void constantNarrowingRequiresRepresentableValueAndSmallTarget() {
        assertTrue(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.BYTE, n(127)));
        assertTrue(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.BYTE, n(-128)));
        assertFalse(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.BYTE, n(128)));
        assertTrue(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.CHAR, n(65535)));
        assertFalse(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.CHAR, n(-1)));
        assertTrue(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.SHORT, n(-32768)));
        // not a constant -> never narrows
        assertFalse(TypeSystem.isAssignmentCompatible(IntegerType.INT, IntegerType.BYTE, null));
        // long constants never narrow implicitly
        assertFalse(TypeSystem.isAssignmentCompatible(IntegerType.LONG, IntegerType.INT, n(1)));
        // int constants never narrow to int/long targets through this rule
        assertFalse(TypeSystem.isAssignmentCompatible(IntegerType.LONG, IntegerType.BYTE, n(1)));
    }

    @Test void resolvesNamesAndRejectsUnknownOnes() {
        assertEquals(IntegerType.SHORT, TypeSystem.resolve("short").orElseThrow());
        assertTrue(TypeSystem.resolve("boolean").isEmpty());
        assertTrue(TypeSystem.resolve(null).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> IntegerType.require("float"));
    }

    @Test void promotionFollowsJavaNumericPromotion() {
        for (IntegerType t : new IntegerType[]{IntegerType.BYTE, IntegerType.SHORT, IntegerType.CHAR, IntegerType.INT}) {
            assertEquals(IntegerType.INT, IntegerPromotion.unary(t), "unary " + t);
            assertEquals(IntegerType.INT, IntegerPromotion.binary(t, IntegerType.BYTE), "binary " + t);
            assertEquals(IntegerType.LONG, IntegerPromotion.binary(t, IntegerType.LONG), "binary long " + t);
            assertEquals(IntegerType.LONG, IntegerPromotion.binary(IntegerType.LONG, t), "binary long' " + t);
        }
        assertEquals(IntegerType.LONG, IntegerPromotion.unary(IntegerType.LONG));
        // shift result type depends on the LEFT operand only
        assertEquals(IntegerType.INT, IntegerPromotion.shift(IntegerType.BYTE));
        assertEquals(IntegerType.LONG, IntegerPromotion.shift(IntegerType.LONG));
    }

    @Test void everyTypeHasConsistentRangeAndWidth() {
        for (IntegerType t : IntegerType.values()) {
            assertTrue(t.contains(t.minValue()));
            assertTrue(t.contains(t.maxValue()));
            assertFalse(t.contains(t.maxValue().add(BigInteger.ONE)));
            assertFalse(t.contains(t.minValue().subtract(BigInteger.ONE)));
            assertEquals(t.byteSize() * 8, t.bitWidth());
            BigInteger span = t.maxValue().subtract(t.minValue()).add(BigInteger.ONE);
            assertEquals(BigInteger.ONE.shiftLeft(t.bitWidth()), span, t + " must cover 2^bits values");
        }
    }
}
