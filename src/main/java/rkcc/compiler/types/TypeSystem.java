package rkcc.compiler.types;

import java.util.Objects;
import java.util.Optional;

/** Java integral assignment and promotion rules for the supported language subset. */
public final class TypeSystem {
    private TypeSystem() {}

    public static Optional<IntegerType> resolve(String name) {
        return IntegerType.fromName(name);
    }

    /** True when Java permits an implicit primitive widening conversion. */
    public static boolean canWiden(IntegerType source, IntegerType target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (source == target) return true;
        return switch (source) {
            case BYTE -> target == IntegerType.SHORT || target == IntegerType.INT || target == IntegerType.LONG;
            case SHORT -> target == IntegerType.INT || target == IntegerType.LONG;
            case CHAR -> target == IntegerType.INT || target == IntegerType.LONG;
            case INT -> target == IntegerType.LONG;
            case LONG -> false;
        };
    }

    /**
     * Assignment conversion: widening is always permitted; an int constant may
     * narrow to byte, short or char when its value is representable.
     */
    public static boolean isAssignmentCompatible(
            IntegerType source, IntegerType target, java.math.BigInteger constantValue) {
        if (canWiden(source, target)) return true;
        boolean constantNarrowableSource = source == IntegerType.BYTE
                || source == IntegerType.SHORT || source == IntegerType.CHAR || source == IntegerType.INT;
        return constantNarrowableSource
                && (target == IntegerType.BYTE || target == IntegerType.SHORT || target == IntegerType.CHAR)
                && constantValue != null
                && target.contains(constantValue);
    }

    public static IntegerType unaryNumericPromotion(IntegerType type) {
        Objects.requireNonNull(type, "type");
        return (type == IntegerType.LONG) ? IntegerType.LONG : IntegerType.INT;
    }

    public static IntegerType binaryNumericPromotion(IntegerType left, IntegerType right) {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
        return (left == IntegerType.LONG || right == IntegerType.LONG)
                ? IntegerType.LONG : IntegerType.INT;
    }
}
