package rkcc.compiler.semantic;

import java.math.BigInteger;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import rkcc.compiler.types.IntegerPromotion;
import rkcc.compiler.types.IntegerType;
import rkcc.compiler.types.TypeSystem;

/**
 * Type-checking rules for the integral subset: assignment compatibility,
 * operator validity and operator result types. {@link SemanticAnalyzer}
 * walks the tree and delegates every typing decision to this class.
 */
public final class TypeChecker {
    public static final Set<String> UNARY_OPERATORS = Set.of("+", "-", "~");
    public static final Set<String> SHIFT_OPERATORS = Set.of("<<", ">>", ">>>");
    public static final Set<String> BINARY_OPERATORS =
            Set.of("+", "-", "*", "/", "%", "&", "|", "^", "<<", ">>", ">>>");

    public boolean isUnaryOperator(String op) { return op != null && UNARY_OPERATORS.contains(op); }

    public boolean isBinaryOperator(String op) { return op != null && BINARY_OPERATORS.contains(op); }

    public boolean isShiftOperator(String op) { return op != null && SHIFT_OPERATORS.contains(op); }

    /** Result type of a unary operator after unary numeric promotion. */
    public IntegerType unaryResultType(IntegerType operand) {
        return IntegerPromotion.unary(Objects.requireNonNull(operand, "operand"));
    }

    /**
     * Result type of a binary operator. Shifts take the promoted type of the
     * left operand only; every other operator uses binary numeric promotion.
     */
    public IntegerType binaryResultType(String op, IntegerType left, IntegerType right) {
        Objects.requireNonNull(left, "left");
        Objects.requireNonNull(right, "right");
        return isShiftOperator(op) ? IntegerPromotion.shift(left) : IntegerPromotion.binary(left, right);
    }

    /**
     * Checks assignment conversion. Returns an empty Optional when the
     * assignment is legal, otherwise a semantic error message.
     *
     * @param constant the compile-time constant value of the source, or null
     */
    public Optional<String> checkAssignment(IntegerType source, IntegerType target, BigInteger constant) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (TypeSystem.isAssignmentCompatible(source, target, constant)) return Optional.empty();
        String detail = constant == null
                ? " (a non-constant " + source + " expression needs an explicit cast)"
                : " (constant value " + constant + " does not fit in " + target + ")";
        return Optional.of("Cannot implicitly convert " + source + " to " + target + detail);
    }
}
