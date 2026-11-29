package rkcc.compiler.semantic;

import java.math.BigInteger;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import rkcc.compiler.ast.AstNode;
import rkcc.compiler.diagnostics.Diagnostic;
import rkcc.compiler.diagnostics.DiagnosticCode;
import rkcc.compiler.diagnostics.DiagnosticCollector;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.types.IntegerType;
import rkcc.compiler.types.RangeValidator;
import rkcc.compiler.types.TypeConverter;

/**
 * Semantic analyzer for the initial Java integral subset.
 *
 * <p>The parser owns concrete AST classes. Supply a {@link SemanticAstAdapter}
 * to map those classes to {@link SemanticNode}; this avoids guessing child
 * accessors or coupling semantic analysis to an unfinished parser.</p>
 */
public final class SemanticAnalyzer {
    private static final BigInteger ZERO = BigInteger.ZERO;
    private final RangeValidator rangeValidator = new RangeValidator();
    private final TypeConverter converter = new TypeConverter();
    private final TypeChecker checker = new TypeChecker();

    public SemanticAnalysisResult analyze(AstNode root, SemanticAstAdapter adapter,
                                          DiagnosticCollector diagnostics) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        if (adapter == null) throw new IllegalArgumentException("adapter must not be null");
        return analyze(adapter.adapt(root), diagnostics);
    }

    public SemanticAnalysisResult analyze(SemanticNode root, DiagnosticCollector diagnostics) {
        if (root == null) throw new IllegalArgumentException("root must not be null");
        if (diagnostics == null) throw new IllegalArgumentException("diagnostics must not be null");
        State state = new State(diagnostics);
        visitStatement(root, state);
        return new SemanticAnalysisResult(new TypedAst(state.types, state.constants),
                state.symbols.snapshotVisible(), diagnostics.getDiagnostics());
    }

    private void visitStatement(SemanticNode node, State state) {
        switch (node.kind()) {
            case PROGRAM -> node.children().forEach(child -> visitStatement(child, state));
            case BLOCK -> {
                state.symbols.enterScope();
                try {
                    node.children().forEach(child -> visitStatement(child, state));
                } finally {
                    state.symbols.exitScope();
                }
            }
            case VARIABLE_DECLARATION -> declare(node, state);
            case ASSIGNMENT -> assign(node, state);
            case EXPRESSION_STATEMENT -> evaluate(node.child(0), state);
            default -> evaluate(node, state);
        }
    }

    private void declare(SemanticNode node, State state) {
        IntegerType declaredType = requireType(node.typeName(), node, state);
        if (declaredType == null) return;

        Eval initializer = node.children().isEmpty() ? null : evaluate(node.child(0), state);
        if (initializer != null) {
            checkAssignment(initializer, declaredType, node.child(0), state);
        }

        Symbol symbol = new Symbol(node.name(), declaredType, state.symbols.scopeDepth(),
                location(node), node.isFinal(),
                node.isFinal() && initializer != null && initializer.constant() != null
                        ? Optional.of(initializer.constant()) : Optional.empty());
        boolean sameScope = state.symbols.resolveInCurrentScope(node.name()).isPresent();
        if (!state.symbols.declareLocal(symbol)) {
            report(state, DiagnosticCode.SEM_DUPLICATE_DECLARATION,
                    "Variable '" + node.name() + "' is already declared in "
                            + (sameScope ? "this scope" : "an enclosing scope"), node);
        } else if (initializer != null) {
            // A declaration with an initializer is definitely assigned.
            state.assigned.add(symbol);
        }
        annotate(node, declaredType, state);
    }

    private void assign(SemanticNode node, State state) {
        Symbol symbol = state.symbols.resolve(node.name()).orElse(null);
        if (symbol == null) {
            report(state, DiagnosticCode.SEM_UNDEFINED_VARIABLE,
                    "Cannot assign to undeclared variable '" + node.name() + "'", node);
            if (!node.children().isEmpty()) evaluate(node.child(0), state);
            return;
        }
        Eval value = evaluate(node.child(0), state);
        // A final variable may be assigned exactly once (blank final); any
        // assignment after it is definitely assigned is an error.
        if (symbol.isFinal() && state.assigned.contains(symbol)) {
            report(state, DiagnosticCode.SEM_FINAL_REASSIGNMENT,
                    "Cannot assign a value to final variable '" + symbol.name() + "'", node);
        } else {
            checkAssignment(value, symbol.type(), node.child(0), state);
            state.assigned.add(symbol);
        }
        annotate(node, symbol.type(), state);
    }

    private Eval evaluate(SemanticNode node, State state) {
        Eval result = switch (node.kind()) {
            case IDENTIFIER -> identifier(node, state);
            case INTEGER_LITERAL -> integerLiteral(node, state);
            case CHARACTER_LITERAL -> characterLiteral(node, state);
            case BINARY_EXPRESSION -> binary(node, state);
            case UNARY_EXPRESSION -> unary(node, state);
            case CAST_EXPRESSION -> cast(node, state);
            default -> {
                report(state, DiagnosticCode.TYP_TYPE_MISMATCH,
                        "Node kind '" + node.kind() + "' is not a valid integral expression", node);
                yield Eval.unknown();
            }
        };
        if (result.type() != null) annotate(node, result, state);
        return result;
    }

    private Eval identifier(SemanticNode node, State state) {
        Symbol symbol = state.symbols.resolve(node.name()).orElse(null);
        if (symbol == null) {
            report(state, DiagnosticCode.SEM_UNDEFINED_VARIABLE,
                    "Variable '" + node.name() + "' is not declared", node);
            return Eval.unknown();
        }
        if (!state.assigned.contains(symbol)) {
            report(state, DiagnosticCode.SEM_UNINITIALIZED_VARIABLE,
                    "Variable '" + node.name() + "' might not have been initialized", node);
        }
        BigInteger constant = symbol.isFinal() ? symbol.constantValue().orElse(null) : null;
        return new Eval(symbol.type(), constant);
    }

    private Eval integerLiteral(SemanticNode node, State state) {
        try {
            RangeValidator.ParsedIntegerLiteral parsed =
                    rangeValidator.parseJavaIntegerLiteral(node.literal());
            return new Eval(parsed.type(), parsed.value());
        } catch (IllegalArgumentException ex) {
            report(state, DiagnosticCode.TYP_INTEGER_OUT_OF_RANGE, ex.getMessage(), node);
            return Eval.unknown();
        }
    }


    private Eval characterLiteral(SemanticNode node, State state) {
        try {
            String raw = node.literal();
            if (raw == null || raw.length() < 3 || raw.charAt(0) != '\''
                    || raw.charAt(raw.length() - 1) != '\'') {
                throw new IllegalArgumentException("Invalid character literal: " + raw);
            }
            int value = parseCharacterBody(raw.substring(1, raw.length() - 1));
            return new Eval(IntegerType.CHAR, BigInteger.valueOf(value));
        } catch (IllegalArgumentException ex) {
            report(state, DiagnosticCode.TYP_INTEGER_OUT_OF_RANGE, ex.getMessage(), node);
            return Eval.unknown();
        }
    }

    /** Decodes the text between the quotes of a Java char literal. */
    private static int parseCharacterBody(String body) {
        if (body.length() == 1) {
            char c = body.charAt(0);
            if (c == '\'' || c == '\\' || c == '\n' || c == '\r') {
                throw new IllegalArgumentException("Invalid character literal: '" + body + "'");
            }
            return c;
        }
        if (body.charAt(0) != '\\') {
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
                    if (e >= '0' && e <= '7') yield e - '0';
                    throw new IllegalArgumentException("Unsupported character escape: " + body);
                }
            };
        }
        if (e == 'u' && body.length() == 6) {
            try {
                return Integer.parseInt(body.substring(2), 16);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid unicode escape: " + body, ex);
            }
        }
        if (e >= '0' && e <= '7') {
            String digits = body.substring(1);
            boolean ok = digits.length() <= 3 && digits.chars().allMatch(ch -> ch >= '0' && ch <= '7')
                    && (digits.length() < 3 || digits.charAt(0) <= '3');
            if (ok) return Integer.parseInt(digits, 8);
        }
        throw new IllegalArgumentException("Unsupported character escape: " + body);
    }

    private Eval unary(SemanticNode node, State state) {
        // Java permits the decimal magnitude of MIN_VALUE only as the direct
        // operand of unary minus (JLS decimal literal special case).
        if ("-".equals(node.operator()) && node.child(0).kind() == SemanticNode.Kind.INTEGER_LITERAL) {
            String raw = node.child(0).literal();
            if ("2147483648".equals(raw)) {
                Eval special = new Eval(IntegerType.INT, BigInteger.valueOf(Integer.MIN_VALUE));
                annotate(node.child(0), special.type(), state);
                annotate(node, special, state);
                return special;
            }
            if ("9223372036854775808L".equalsIgnoreCase(raw)) {
                Eval special = new Eval(IntegerType.LONG, BigInteger.valueOf(Long.MIN_VALUE));
                annotate(node.child(0), special.type(), state);
                annotate(node, special, state);
                return special;
            }
        }
        Eval operand = evaluate(node.child(0), state);
        if (operand.type() == null) return Eval.unknown();
        IntegerType promoted = checker.unaryResultType(operand.type());
        BigInteger constant = null;
        if (operand.constant() != null) {
            constant = switch (node.operator()) {
                case "+" -> operand.constant();
                case "-" -> operand.constant().negate();
                case "~" -> operand.constant().not();
                default -> null;
            };
            if (constant == null) {
                report(state, DiagnosticCode.TYP_TYPE_MISMATCH,
                        "Unsupported unary operator '" + node.operator() + "'", node);
                return Eval.unknown();
            }
            constant = wrap(constant, promoted);
        } else if (!checker.isUnaryOperator(node.operator())) {
            report(state, DiagnosticCode.TYP_TYPE_MISMATCH,
                    "Unsupported unary operator '" + node.operator() + "'", node);
            return Eval.unknown();
        }
        return new Eval(promoted, constant);
    }

    private Eval binary(SemanticNode node, State state) {
        Eval left = evaluate(node.child(0), state);
        Eval right = evaluate(node.child(1), state);
        if (left.type() == null || right.type() == null) return Eval.unknown();
        String op = node.operator();
        if (!checker.isBinaryOperator(op)) {
            report(state, DiagnosticCode.TYP_TYPE_MISMATCH,
                    "Unsupported integral binary operator '" + op + "'", node);
            return Eval.unknown();
        }
        IntegerType resultType = checker.binaryResultType(op, left.type(), right.type());
        // Java: x / 0 and x % 0 compile (javac warns) and throw at run time; an
        // expression dividing by a constant zero is NOT a constant expression.
        if ((op.equals("/") || op.equals("%")) && ZERO.equals(right.constant())) {
            state.diagnostics.reportWarning(DiagnosticCode.SEM_CONSTANT_DIVISION_BY_ZERO,
                    "Division or remainder by zero; this will throw ArithmeticException at run time",
                    location(node));
            return new Eval(resultType, null);
        }
        if (left.constant() == null || right.constant() == null) return new Eval(resultType, null);
        BigInteger value;
        try {
            value = switch (op) {
                case "+" -> left.constant().add(right.constant());
                case "-" -> left.constant().subtract(right.constant());
                case "*" -> left.constant().multiply(right.constant());
                case "/" -> left.constant().divide(right.constant());
                case "%" -> left.constant().remainder(right.constant());
                case "&" -> left.constant().and(right.constant());
                case "|" -> left.constant().or(right.constant());
                case "^" -> left.constant().xor(right.constant());
                case "<<" -> left.constant().shiftLeft(shiftDistance(right.constant(), resultType));
                case ">>" -> left.constant().shiftRight(shiftDistance(right.constant(), resultType));
                case ">>>" -> unsignedShiftRight(left.constant(), shiftDistance(right.constant(), resultType), resultType);
                default -> throw new IllegalStateException("Unexpected operator " + op);
            };
        } catch (ArithmeticException ex) {
            report(state, DiagnosticCode.TYP_TYPE_MISMATCH, ex.getMessage(), node);
            return Eval.unknown();
        }
        return new Eval(resultType, wrap(value, resultType));
    }

    private Eval cast(SemanticNode node, State state) {
        IntegerType target = requireType(node.typeName(), node, state);
        Eval operand = evaluate(node.child(0), state);
        if (target == null || operand.type() == null) return Eval.unknown();
        BigInteger value = operand.constant() == null
                ? null : converter.explicitCast(operand.constant(), target);
        return new Eval(target, value);
    }

    private void checkAssignment(Eval value, IntegerType target, SemanticNode at, State state) {
        if (value.type() == null) return;
        checker.checkAssignment(value.type(), target, value.constant()).ifPresent(message ->
                report(state, DiagnosticCode.TYP_INVALID_CONVERSION, message, at));
    }

    private IntegerType requireType(String name, SemanticNode node, State state) {
        Optional<IntegerType> type = IntegerType.fromName(name);
        if (type.isEmpty()) {
            report(state, DiagnosticCode.TYP_UNSUPPORTED_TYPE,
                    "Unsupported integral type '" + name + "'", node);
            return null;
        }
        return type.get();
    }

    private void annotate(SemanticNode node, IntegerType type, State state) {
        if (node.sourceNode() != null) state.types.put(node.sourceNode(), type);
    }

    private void annotate(SemanticNode node, Eval eval, State state) {
        annotate(node, eval.type(), state);
        if (node.sourceNode() != null && eval.constant() != null) {
            state.constants.put(node.sourceNode(), eval.constant());
        }
    }

    private void report(State state, DiagnosticCode code, String message, SemanticNode node) {
        state.diagnostics.reportError(code, message == null ? code.defaultDescription() : message, location(node));
    }

    private SourceLocation location(SemanticNode node) {
        return node.sourceNode() == null ? null : node.sourceNode().location().orElse(null);
    }

    private BigInteger wrap(BigInteger value, IntegerType type) {
        return converter.explicitCast(value, type);
    }

    private int shiftDistance(BigInteger distance, IntegerType type) {
        return distance.intValue() & (type == IntegerType.LONG ? 0x3f : 0x1f);
    }

    private BigInteger unsignedShiftRight(BigInteger value, int distance, IntegerType type) {
        BigInteger unsigned = value.mod(BigInteger.ONE.shiftLeft(type.bitWidth()));
        return unsigned.shiftRight(distance);
    }

    private record Eval(IntegerType type, BigInteger constant) {
        static Eval unknown() { return new Eval(null, null); }
    }

    private static final class State {
        final SymbolTable symbols = new SymbolTable();
        final IdentityHashMap<AstNode, rkcc.compiler.types.TypeDescriptor> types = new IdentityHashMap<>();
        final IdentityHashMap<AstNode, BigInteger> constants = new IdentityHashMap<>();
        /** Variables that are definitely assigned (identity of the Symbol instance). */
        final Set<Symbol> assigned = Collections.newSetFromMap(new IdentityHashMap<>());
        final DiagnosticCollector diagnostics;
        State(DiagnosticCollector diagnostics) { this.diagnostics = diagnostics; }
    }
}
