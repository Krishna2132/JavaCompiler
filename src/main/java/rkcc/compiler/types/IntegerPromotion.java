package rkcc.compiler.types;

import java.util.Objects;

/** Implements Java unary and binary numeric promotion for integral operands. */
public final class IntegerPromotion {
    private IntegerPromotion() {}

    public static IntegerType unary(IntegerType operand) {
        return TypeSystem.unaryNumericPromotion(Objects.requireNonNull(operand, "operand"));
    }

    public static IntegerType binary(IntegerType left, IntegerType right) {
        return TypeSystem.binaryNumericPromotion(
                Objects.requireNonNull(left, "left"), Objects.requireNonNull(right, "right"));
    }

    /** Shift result type is the unary-promoted type of the left operand. */
    public static IntegerType shift(IntegerType left) {
        return unary(left);
    }
}
