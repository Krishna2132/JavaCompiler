package rkcc.compiler.parser;

import java.util.Optional;
import java.util.Set;
import rkcc.compiler.ast.AstNode;
import rkcc.compiler.core.AbstractTypeParser;
import rkcc.compiler.core.AssemblyBackend;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.lexer.Token;
import rkcc.compiler.lexer.TokenStream;
import rkcc.compiler.types.IntegerType;
import rkcc.compiler.types.TypeDescriptor;

/**
 * Concrete {@link AbstractTypeParser} implementation handling Java's supported
 * integral type keywords ({@code byte}, {@code short}, {@code char}, {@code int},
 * and {@code long}) and delegating type-level assembly hooks to an {@link AssemblyBackend}.
 */
public final class IntegralTypeParser extends AbstractTypeParser<AstNode> {

    private static final Set<String> SUPPORTED_TYPES = Set.of("byte", "short", "char", "int", "long");

    /**
     * Creates an integral type parser without a pre-bound assembly backend.
     */
    public IntegralTypeParser() {
        super();
    }

    /**
     * Creates an integral type parser bound to {@code assemblyBackend}.
     *
     * @param assemblyBackend non-null backend for delegation
     */
    public IntegralTypeParser(AssemblyBackend assemblyBackend) {
        super(assemblyBackend);
    }

    @Override
    public TypeDescriptor getTypeDescriptor() {
        return IntegerType.INT;
    }

    @Override
    public Set<String> getSupportedTypeNames() {
        return SUPPORTED_TYPES;
    }

    @Override
    protected boolean supportsCurrentTokens(TokenStream tokens) {
        Token current = tokens.peek();
        return current.isPrimitiveTypeKeyword() && IntegerType.fromName(current.lexeme()).isPresent();
    }

    @Override
    protected AstNode parseTypeConstruct(TokenStream tokens) {
        Token typeToken = tokens.advance();
        IntegerType resolved = IntegerType.require(typeToken.lexeme());
        return new ParsedTypeKeywordNode(resolved, typeToken.location());
    }

    /**
     * Immutable AST node representing a parsed integral type keyword and its
     * resolved {@link IntegerType} descriptor.
     */
    public record ParsedTypeKeywordNode(
            IntegerType integerType,
            SourceLocation sourceLocation) implements AstNode {

        @Override
        public String nodeKind() {
            return "TypeKeyword";
        }

        @Override
        public Optional<TypeDescriptor> typeDescriptor() {
            return Optional.of(integerType);
        }

        @Override
        public Optional<SourceLocation> location() {
            return Optional.of(sourceLocation);
        }
    }
}
