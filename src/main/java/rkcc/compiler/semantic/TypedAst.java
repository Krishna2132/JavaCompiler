package rkcc.compiler.semantic;

import java.math.BigInteger;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import rkcc.compiler.ast.AstNode;
import rkcc.compiler.types.TypeDescriptor;

/** Resolved type annotations keyed by the identity of their original AST nodes. */
public final class TypedAst {
    private final Map<AstNode, TypeDescriptor> types;
    private final Map<AstNode, BigInteger> constants;

    TypedAst(Map<AstNode, TypeDescriptor> source) {
        this(source, Map.of());
    }

    TypedAst(Map<AstNode, TypeDescriptor> source, Map<AstNode, BigInteger> constantSource) {
        IdentityHashMap<AstNode, TypeDescriptor> copy = new IdentityHashMap<>();
        copy.putAll(source);
        this.types = Collections.unmodifiableMap(copy);
        IdentityHashMap<AstNode, BigInteger> constantCopy = new IdentityHashMap<>();
        constantCopy.putAll(constantSource);
        this.constants = Collections.unmodifiableMap(constantCopy);
    }

    /**
     * Compile-time constant value of an expression after Java wrap-around,
     * e.g. {@code 2147483647 + 1} yields {@code -2147483648}. Empty when the
     * value is only known at run time.
     */
    public Optional<BigInteger> constantOf(AstNode node) {
        return Optional.ofNullable(constants.get(node));
    }

    public Optional<TypeDescriptor> typeOf(AstNode node) {
        return Optional.ofNullable(types.get(node));
    }

    public Map<AstNode, TypeDescriptor> typeMap() { return types; }
}
