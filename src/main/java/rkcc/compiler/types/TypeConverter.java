package rkcc.compiler.types;

import java.math.BigInteger;
import java.util.Objects;

/** Validates and performs Java integral widening, constant narrowing and explicit casts. */
public final class TypeConverter {
    public enum ConversionKind { IDENTITY, WIDENING, CONSTANT_NARROWING, EXPLICIT_NARROWING }

    public ConversionKind classify(IntegerType source, IntegerType target, BigInteger constantValue) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (source == target) return ConversionKind.IDENTITY;
        if (TypeSystem.canWiden(source, target)) return ConversionKind.WIDENING;
        if (TypeSystem.isAssignmentCompatible(source, target, constantValue)) {
            return ConversionKind.CONSTANT_NARROWING;
        }
        throw new IllegalArgumentException("Cannot implicitly convert " + source + " to " + target);
    }

    public BigInteger convertAssignment(
            IntegerType source, IntegerType target, BigInteger value, boolean isConstant) {
        classify(source, target, isConstant ? value : null);
        return value;
    }

    public ConversionKind classifyExplicit(IntegerType source, IntegerType target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        if (source == target) return ConversionKind.IDENTITY;
        if (TypeSystem.canWiden(source, target)) return ConversionKind.WIDENING;
        return ConversionKind.EXPLICIT_NARROWING;
    }

    /** Java primitive narrowing casts retain the low-order bits, then interpret the target type. */
    public BigInteger explicitCast(BigInteger value, IntegerType target) {
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(target, "target");
        BigInteger modulus = BigInteger.ONE.shiftLeft(target.bitWidth());
        BigInteger lowBits = value.mod(modulus);
        if (!target.isSigned()) return lowBits;
        BigInteger signBit = BigInteger.ONE.shiftLeft(target.bitWidth() - 1);
        return lowBits.compareTo(signBit) >= 0 ? lowBits.subtract(modulus) : lowBits;
    }
}
