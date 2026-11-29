package rkcc.compiler.semantic;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import rkcc.compiler.types.IntegerType;

class TypeCheckerTest {
    private final TypeChecker checker = new TypeChecker();

    @Test void assignmentErrorsExplainWhatIsWrong() {
        assertTrue(checker.checkAssignment(IntegerType.INT, IntegerType.LONG, null).isEmpty());
        assertTrue(checker.checkAssignment(IntegerType.INT, IntegerType.BYTE, BigInteger.valueOf(100)).isEmpty());

        String range = checker.checkAssignment(IntegerType.INT, IntegerType.BYTE, BigInteger.valueOf(200)).orElseThrow();
        assertTrue(range.contains("200") && range.contains("byte"), range);

        String cast = checker.checkAssignment(IntegerType.INT, IntegerType.BYTE, null).orElseThrow();
        assertTrue(cast.contains("explicit cast"), cast);
    }

    @Test void operatorTablesAndResultTypes() {
        assertTrue(checker.isUnaryOperator("~"));
        assertFalse(checker.isUnaryOperator("!"));
        assertFalse(checker.isUnaryOperator(null));
        assertTrue(checker.isBinaryOperator(">>>"));
        assertFalse(checker.isBinaryOperator("&&"));
        assertTrue(checker.isShiftOperator("<<"));
        assertFalse(checker.isShiftOperator("+"));

        assertEquals(IntegerType.INT, checker.binaryResultType("+", IntegerType.BYTE, IntegerType.BYTE));
        assertEquals(IntegerType.LONG, checker.binaryResultType("*", IntegerType.INT, IntegerType.LONG));
        // shift: type of the left operand only, even when the shift count is long
        assertEquals(IntegerType.INT, checker.binaryResultType("<<", IntegerType.BYTE, IntegerType.LONG));
        assertEquals(IntegerType.LONG, checker.binaryResultType("<<", IntegerType.LONG, IntegerType.BYTE));
        assertEquals(IntegerType.INT, checker.unaryResultType(IntegerType.CHAR));
    }
}
