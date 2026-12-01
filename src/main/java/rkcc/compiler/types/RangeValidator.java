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

    /**
     * Checks whether {@code raw} is the special decimal magnitude {@code 2147483648}
     * permitted directly under unary minus, including valid Java digit underscores.
     */
    public boolean isMinIntDecimalLiteral(String raw) {
        return isSpecialMinDecimalMagnitude(raw, "2147483648", false);
    }

    /**
     * Checks whether {@code raw} is the special decimal magnitude {@code 9223372036854775808L}
     * (or {@code l}) permitted directly under unary minus, including valid Java digit underscores.
     */
    public boolean isMinLongDecimalLiteral(String raw) {
        return isSpecialMinDecimalMagnitude(raw, "9223372036854775808", true);
    }

    /**
     * Decodes a Java character literal such as {@code 'A'}, {@code '\n'}, {@code '\377'},
     * or {@code '\u0041'} (including multiple {@code u} markers per JLS 3.3) into its
     * unsigned 16-bit code unit {@code [0, 65535]}.
     */
    public int parseJavaCharacterLiteral(String raw) {
        if (raw == null || raw.length() < 3 || raw.charAt(0) != '\'' || raw.charAt(raw.length() - 1) != '\'') {
            throw new IllegalArgumentException("Invalid character literal: " + raw);
        }
        String body = raw.substring(1, raw.length() - 1);
        if (body.length() == 1) {
            char c = body.charAt(0);
            if (c == '\'' || c == '\\' || c == '\n' || c == '\r') {
                throw new IllegalArgumentException("Invalid character literal: '" + body + "'");
            }
            return c;
        }
        if (body.isEmpty() || body.charAt(0) != '\\') {
            throw new IllegalArgumentException("Character literal must contain one character");
        }
        char e = body.charAt(1);
        if (body.length() == 2) {
            return switch (e) {
                case 'n' -> 10;
                case 'r' -> 13;
                case 't' -> 9;
                case 'b' -> 8;
                case 'f' -> 12;
                case 's' -> 32;
                case '\'' -> 39;
                case '"' -> 34;
                case '\\' -> 92;
                default -> {
                    if (e >= '0' && e <= '7') {
                        yield e - '0';
                    }
                    throw new IllegalArgumentException("Unsupported character escape: " + body);
                }
            };
        }
        if (e == 'u') {
            int idx = 1;
            while (idx < body.length() && body.charAt(idx) == 'u') {
                idx++;
            }
            if (body.length() - idx == 4) {
                try {
                    return Integer.parseInt(body.substring(idx), 16);
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("Invalid unicode escape: " + body, ex);
                }
            }
            throw new IllegalArgumentException("Invalid unicode escape: " + body);
        }
        if (e >= '0' && e <= '7') {
            String digits = body.substring(1);
            boolean ok = digits.length() <= 3
                    && digits.chars().allMatch(ch -> ch >= '0' && ch <= '7')
                    && (digits.length() < 3 || digits.charAt(0) <= '3');
            if (ok) {
                return Integer.parseInt(digits, 8);
            }
        }
        throw new IllegalArgumentException("Unsupported character escape: " + body);
    }

    private static boolean isSpecialMinDecimalMagnitude(String raw, String expectedDigits, boolean requireLongSuffix) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        boolean hasLongSuffix = raw.endsWith("l") || raw.endsWith("L");
        if (requireLongSuffix != hasLongSuffix) {
            return false;
        }
        String body = hasLongSuffix ? raw.substring(0, raw.length() - 1) : raw;
        if (body.isEmpty() || !Character.isDigit(body.charAt(0))) {
            return false;
        }
        try {
            validateUnderscores(body, 10);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        return expectedDigits.equals(body.replace("_", ""));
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
