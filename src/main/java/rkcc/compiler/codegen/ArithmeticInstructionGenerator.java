package rkcc.compiler.codegen;

/** Emits x86-64 instructions for +, -, *, /, % and unary negation with Java semantics. */
public class ArithmeticInstructionGenerator {
    private final AssemblyEmitter emitter;

    public ArithmeticInstructionGenerator(AssemblyEmitter emitter) {
        this.emitter = emitter;
    }

    public void add(String leftReg, String rightReg, boolean isLong) {
        emitter.emit("add", sized(leftReg, isLong), sized(rightReg, isLong));
    }

    public void sub(String leftReg, String rightReg, boolean isLong) {
        emitter.emit("sub", sized(leftReg, isLong), sized(rightReg, isLong));
    }

    public void mul(String leftReg, String rightReg, boolean isLong) {
        emitter.emit("imul", sized(leftReg, isLong), sized(rightReg, isLong));
    }

    public void negate(String reg, boolean isLong) {
        emitter.emit("neg", sized(reg, isLong));
    }

    /**
     * Emits Java-compliant signed division or remainder into {@code leftReg}.
     * Checks divisor == 0 (jumping to __div_zero) and handles MIN_VALUE / -1
     * without triggering a hardware divide-overflow trap.
     */
    public void divide(String leftReg, String rightReg, boolean isLong, boolean isRemainder) {
        String left = sized(leftReg, isLong);
        String right = sized(rightReg, isLong);
        String normalLabel = emitter.newLabel("div_ok");
        String doneLabel = emitter.newLabel("div_done");

        emitter.emit("test", right, right);
        emitter.emit("jz", "__div_zero");

        if (isLong) {
            emitter.emit("mov", "rax", "0x8000000000000000");
            emitter.emit("cmp", left, "rax");
        } else {
            emitter.emit("cmp", left, "-2147483648");
        }
        emitter.emit("jne", normalLabel);
        emitter.emit("cmp", right, "-1");
        emitter.emit("jne", normalLabel);

        // Java spec: MIN_VALUE / -1 == MIN_VALUE (already in left) and MIN_VALUE % -1 == 0.
        if (isRemainder) {
            String left32 = RegisterAllocator.reg32(leftReg);
            emitter.emit("xor", left32, left32);
        }
        emitter.emit("jmp", doneLabel);

        emitter.label(normalLabel);
        if (isLong) {
            emitter.emit("mov", "rax", left);
            emitter.emit("cqo");
            emitter.emit("idiv", right);
            emitter.emit("mov", left, isRemainder ? "rdx" : "rax");
        } else {
            emitter.emit("mov", "eax", left);
            emitter.emit("cdq");
            emitter.emit("idiv", right);
            emitter.emit("mov", left, isRemainder ? "edx" : "eax");
        }
        emitter.label(doneLabel);
    }

    private static String sized(String reg, boolean isLong) {
        return isLong ? RegisterAllocator.reg64(reg) : RegisterAllocator.reg32(reg);
    }
}
