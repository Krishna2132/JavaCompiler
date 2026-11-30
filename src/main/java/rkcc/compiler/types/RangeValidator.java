package rkcc.compiler.types;

import java.math.BigInteger;
import java.util.Objects;

/** Range checks and Java-style integral literal parsing helpers. */
public final class RangeValidator {
    public boolean isInRange(BigInteger value, IntegerType type) {
        return Objects.requireNonNull(type, "type").contains(value);
    }

    public void requireInRange(BigInteger value, IntegerType type) {
        Objects.requireNonNull(type, "type");
        if (!type.contains(value)) {
            throw new IllegalArgumentException(
                    "Value " + value + " is outside " + type + " range ["
                            + type.minValue() + ", " + type.maxValue() + "]");
        }
    }

    /**
     * Parses decimal, hexadecimal, binary and octal integer literals with an
     * optional L/l suffix. Underscores are accepted between digits.
     */

    public ParsedIntegerLiteral parseJavaIntegerLiteral(String raw) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException("Integer literal is blank");
        String text = raw;
        boolean longSuffix = text.endsWith("l") || text.endsWith("L");
        if (longSuffix) text = text.substring(0, text.length() - 1);
        int radix = 10;
        boolean nonDecimal = false;
        if (text.startsWith("0x") || text.startsWith("0X")) {
            radix = 16; nonDecimal = true;
        } else if (text.startsWith("0b") || text.startsWith("0B")) {
            radix = 2; nonDecimal = true;
        } else if (text.length() > 1 && text.startsWith("0")) {
            radix = 8; nonDecimal = true;
        }
        validateUnderscores(text, radix);
        text = text.replace("_", "");
        if (radix == 16 || radix == 2) text = text.substring(2);
        else if (radix == 8 && text.length() > 1) text = text.substring(1);
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Invalid integer literal: " + raw);
        }
        BigInteger magnitude;
        try {
            magnitude = new BigInteger(text, radix);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid integer literal: " + raw, ex);
        }

        IntegerType type;
        BigInteger value = magnitude;
        if (nonDecimal) {
            BigInteger intUnsignedMax = BigInteger.ONE.shiftLeft(32).subtract(BigInteger.ONE);
            BigInteger longUnsignedMax = BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE);
            if (magnitude.compareTo(longUnsignedMax) > 0) {
                throw new IllegalArgumentException("Integer literal out of range: " + raw);
            }
            if (longSuffix || magnitude.compareTo(intUnsignedMax) > 0) {
                type = IntegerType.LONG;
                if (magnitude.testBit(63)) value = magnitude.subtract(BigInteger.ONE.shiftLeft(64));
            } else {
                type = IntegerType.INT;
                if (magnitude.testBit(31)) value = magnitude.subtract(BigInteger.ONE.shiftLeft(32));
            }
        } else if (longSuffix) {
            if (magnitude.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0) {
                throw new IllegalArgumentException("long literal out of range: " + raw);
            }
            type = IntegerType.LONG;
        } else {
            if (magnitude.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0) {
                throw new IllegalArgumentException(
                        "Decimal integer literal requires an L suffix or a unary minus special case: " + raw);
            }
            type = IntegerType.INT;
        }
        return new ParsedIntegerLiteral(value, type, nonDecimal);
    }

    private static void validateUnderscores(String text, int radix) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) != '_') continue;
            int left = i - 1;
            while (left >= 0 && text.charAt(left) == '_') left--;
            int right = i + 1;
            while (right < text.length() && text.charAt(right) == '_') right++;
            if (left < 0 || right >= text.length()
                    || Character.digit(text.charAt(left), radix) < 0
                    || Character.digit(text.charAt(right), radix) < 0) {
                throw new IllegalArgumentException("Misplaced underscore in integer literal: " + text);
            }
        }
    }

    public record ParsedIntegerLiteral(BigInteger value, IntegerType type, boolean nonDecimal) {}
}
