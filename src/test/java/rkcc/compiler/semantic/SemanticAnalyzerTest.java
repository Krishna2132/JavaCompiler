package rkcc.compiler.semantic;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import rkcc.compiler.ast.AstNode;
import rkcc.compiler.diagnostics.DiagnosticCollector;
import rkcc.compiler.diagnostics.SourceLocation;
import rkcc.compiler.types.TypeDescriptor;

class SemanticAnalyzerTest {
    private static final SemanticAnalyzer ANALYZER = new SemanticAnalyzer();

    @Test void acceptsInRangeByteLiteralAndRejectsOutOfRangeLiteral() {
        var valid = analyze(program(decl("a", "byte", false, integer("100"))));
        assertTrue(valid.success(), valid.diagnostics().toString());

        var invalid = analyze(program(decl("a", "byte", false, integer("200"))));
        assertFalse(invalid.success());
        assertTrue(invalid.diagnostics().stream().anyMatch(d -> d.message().contains("Cannot implicitly convert")));
    }

    @Test void acceptsWideningAndRejectsByteArithmeticAssignment() {
        var widening = analyze(program(
                decl("a", "int", false, integer("10")),
                decl("b", "long", false, id("a"))));
        assertTrue(widening.success(), widening.diagnostics().toString());

        var arithmetic = analyze(program(
                decl("a", "byte", false, integer("10")),
                decl("b", "byte", false, integer("20")),
                decl("c", "byte", false, binary("+", id("a"), id("b")))));
        assertFalse(arithmetic.success());
    }

    @Test void acceptsFinalConstantNarrowingAndChar() {
        var result = analyze(program(
                decl("x", "int", true, integer("10")),
                decl("b", "byte", false, id("x")),
                decl("letter", "char", true, character("'A'")),
                decl("narrowed", "byte", false, id("letter"))));
        assertTrue(result.success(), result.diagnostics().toString());
        assertEquals("byte", result.visibleSymbols().get("b").type().typeName());
    }

    @Test void reportsUndeclaredAndDuplicateVariables() {
        var undeclared = analyze(program(decl("a", "int", false, id("missing"))));
        assertTrue(undeclared.diagnostics().stream().anyMatch(d -> d.message().contains("not declared")));

        var duplicate = analyze(program(
                decl("a", "int", false, integer("1")),
                decl("a", "int", false, integer("2"))));
        assertTrue(duplicate.diagnostics().stream().anyMatch(d -> d.message().contains("already declared")));
    }

    @Test void preservesOverflowAndSupportsExplicitNarrowingCast() {
        var result = analyze(program(
                decl("minimum", "int", false, unary("-", integer("2147483648"))),
                decl("x", "int", false,
                        binary("+", integer("2147483647"), integer("1"))),
                decl("b", "byte", false, cast("byte", integer("130")))));
        assertTrue(result.success(), result.diagnostics().toString());
    }

    @Test void reportsFinalReassignmentAndProducesAstTypeAnnotations() {
        StubAstNode source = new StubAstNode("declaration");
        SemanticNode declaration = new SemanticNode(source,
                SemanticNode.Kind.VARIABLE_DECLARATION, "x", "int", null, null,
                true, List.of(integer("1")));
        var result = analyze(program(declaration, assignment("x", integer("2"))));
        assertFalse(result.success());
        assertEquals("int", result.typedAst().typeOf(source).orElseThrow().typeName());
    }

    @Test void acceptsConcreteAstThroughAnAdapter() {
        StubAstNode root = new StubAstNode("parser-root");
        SemanticNode adapted = program(decl("count", "int", false, integer("42")));
        var result = ANALYZER.analyze(root, ignored -> adapted, new DiagnosticCollector());
        assertTrue(result.success(), result.diagnostics().toString());
        assertEquals("int", result.visibleSymbols().get("count").type().typeName());
    }

    @Test void rejectsLocalShadowingButAllowsReuseAfterBlockEnds() {
        // Java: int x = 1; { int x = 2; }  -> "variable x is already defined"
        var shadow = analyze(program(
                decl("x", "int", false, integer("1")),
                SemanticNode.node(null, SemanticNode.Kind.BLOCK, decl("x", "byte", false, integer("2")))));
        assertFalse(shadow.success());
        assertTrue(shadow.diagnostics().stream().anyMatch(d -> d.message().contains("enclosing scope")));
        assertEquals("int", shadow.visibleSymbols().get("x").type().typeName());

        // Java: { int x = 1; } int x = 2;  -> legal, the first x is out of scope
        var reuse = analyze(program(
                SemanticNode.node(null, SemanticNode.Kind.BLOCK, decl("x", "int", false, integer("1"))),
                decl("x", "int", false, integer("2"))));
        assertTrue(reuse.success(), reuse.diagnostics().toString());
    }

    @Test void blankFinalMayBeAssignedExactlyOnce() {
        var once = analyze(program(
                decl("a", "int", true, null),
                assignment("a", integer("2")),
                decl("b", "int", false, id("a"))));
        assertTrue(once.success(), once.diagnostics().toString());

        var twice = analyze(program(
                decl("a", "int", true, null),
                assignment("a", integer("2")),
                assignment("a", integer("3"))));
        assertFalse(twice.success());
        assertTrue(twice.diagnostics().stream().anyMatch(d ->
                d.code() == rkcc.compiler.diagnostics.DiagnosticCode.SEM_FINAL_REASSIGNMENT));

        var initialized = analyze(program(
                decl("a", "int", true, integer("1")), assignment("a", integer("2"))));
        assertFalse(initialized.success());
    }

    @Test void detectsUseOfUninitializedVariable() {
        var bad = analyze(program(
                decl("a", "int", false, null),
                decl("b", "int", false, id("a"))));
        assertFalse(bad.success());
        assertTrue(bad.diagnostics().stream().anyMatch(d ->
                d.code() == rkcc.compiler.diagnostics.DiagnosticCode.SEM_UNINITIALIZED_VARIABLE));

        var good = analyze(program(
                decl("a", "int", false, null),
                assignment("a", integer("1")),
                decl("b", "int", false, id("a"))));
        assertTrue(good.success(), good.diagnostics().toString());

        var selfRead = analyze(program(
                decl("a", "int", false, null),
                assignment("a", binary("+", id("a"), integer("1")))));
        assertFalse(selfRead.success());
    }

    @Test void supportsOctalAndOtherJavaCharacterEscapes() {
        String bs = "\\";
        String q = "'";
        for (String body : new String[]{bs + "0", bs + "7", bs + "101", bs + "377", bs + "s", bs + "u0041", "A"}) {
            var result = analyze(program(decl("c", "char", false, character(q + body + q))));
            assertTrue(result.success(), body + " -> " + result.diagnostics());
        }
        for (String literal : new String[]{q + bs + "400" + q, q + bs + "8" + q, q + bs + "x" + q,
                q + "ab" + q, q + bs + q, q + q + q}) {
            var result = analyze(program(decl("c", "char", false, character(literal))));
            assertFalse(result.success(), literal + " should be rejected");
        }
    }

    @Test void constantDivisionByZeroIsOnlyAWarningLikeJavac() {
        // javac compiles `int x = 1 / 0;` with a [divzero] warning and throws at run time.
        var collector = new DiagnosticCollector();
        var result = ANALYZER.analyze(program(
                decl("x", "int", false, binary("/", integer("1"), integer("0"))),
                decl("y", "int", false, binary("%", integer("5"), integer("0")))), collector);
        assertTrue(result.success(), result.diagnostics().toString());
        assertEquals(2, collector.getWarnings().size());

        // A division by constant zero is not a constant expression, so it cannot narrow to byte.
        var notConstant = analyze(program(
                decl("b", "byte", false, binary("/", integer("1"), integer("0")))));
        assertFalse(notConstant.success());

        // Non-constant division is untouched.
        var runtime = analyze(program(
                decl("a", "int", false, integer("1")),
                decl("zero", "int", false, integer("0")),
                decl("x", "int", false, binary("/", id("a"), id("zero")))));
        assertTrue(runtime.success(), runtime.diagnostics().toString());
    }

    @Test void example5ProducesSignedWraparoundValue() {
        StubAstNode sum = new StubAstNode("sum");
        SemanticNode plus = SemanticNode.binary(sum, "+", id("a"), integer("1"));
        // final int a = 2147483647; int b = a + 1;  -> -2147483648 at compile time
        var constant = analyze(program(
                decl("a", "int", true, integer("2147483647")),
                decl("b", "int", false, plus)));
        assertTrue(constant.success(), constant.diagnostics().toString());
        assertEquals(java.math.BigInteger.valueOf(Integer.MIN_VALUE),
                constant.typedAst().constantOf(sum).orElseThrow());

        // Pure literals wrap the same way, and long arithmetic wraps at 64 bits.
        StubAstNode literalSum = new StubAstNode("literalSum");
        var literal = analyze(program(decl("b", "int", false,
                SemanticNode.binary(literalSum, "+", integer("2147483647"), integer("1")))));
        assertEquals(java.math.BigInteger.valueOf(Integer.MIN_VALUE),
                literal.typedAst().constantOf(literalSum).orElseThrow());

        StubAstNode longSum = new StubAstNode("longSum");
        var wide = analyze(program(decl("b", "long", false,
                SemanticNode.binary(longSum, "+", integer("9223372036854775807L"), integer("1")))));
        assertEquals(java.math.BigInteger.valueOf(Long.MIN_VALUE),
                wide.typedAst().constantOf(longSum).orElseThrow());

        // Non-final variable: wrap-around happens at run time, so no constant is recorded.
        StubAstNode runtimeSum = new StubAstNode("runtimeSum");
        var runtime = analyze(program(
                decl("a", "int", false, integer("2147483647")),
                decl("b", "int", false, SemanticNode.binary(runtimeSum, "+", id("a"), integer("1")))));
        assertTrue(runtime.success(), runtime.diagnostics().toString());
        assertTrue(runtime.typedAst().constantOf(runtimeSum).isEmpty());
    }

    private static SemanticAnalysisResult analyze(SemanticNode root) {
        return ANALYZER.analyze(root, new DiagnosticCollector());
    }
    private static SemanticNode program(SemanticNode... nodes) {
        return SemanticNode.node(null, SemanticNode.Kind.PROGRAM, nodes);
    }
    private static SemanticNode decl(String name, String type, boolean isFinal, SemanticNode init) {
        return SemanticNode.declaration(new StubAstNode("decl"), name, type, isFinal, init);
    }
    private static SemanticNode id(String name) { return SemanticNode.identifier(new StubAstNode("id"), name); }
    private static SemanticNode integer(String value) { return SemanticNode.integerLiteral(new StubAstNode("int"), value); }
    private static SemanticNode character(String value) { return SemanticNode.characterLiteral(new StubAstNode("char"), value); }
    private static SemanticNode binary(String op, SemanticNode left, SemanticNode right) {
        return SemanticNode.binary(new StubAstNode("binary"), op, left, right);
    }
    private static SemanticNode unary(String operator, SemanticNode operand) {
        return SemanticNode.unary(new StubAstNode("unary"), operator, operand);
    }
    private static SemanticNode cast(String type, SemanticNode operand) {
        return SemanticNode.cast(new StubAstNode("cast"), type, operand);
    }
    private static SemanticNode assignment(String name, SemanticNode value) {
        return SemanticNode.assignment(new StubAstNode("assign"), name, value);
    }

    private record StubAstNode(String nodeKind) implements AstNode {
        @Override public Optional<TypeDescriptor> typeDescriptor() { return Optional.empty(); }
        @Override public Optional<SourceLocation> location() { return Optional.of(SourceLocation.START); }
    }
}
