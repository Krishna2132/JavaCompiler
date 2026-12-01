package rkcc.compiler.codegen;

/** Emits x86-64 instructions for bitwise (&, |, ^, ~) and shift (<<, >>, >>>) ops. */
public class BitwiseInstructionGenerator {
    private final AssemblyEmitter emitter;

    public BitwiseInstructionGenerator(AssemblyEmitter emitter) {
        this.emitter = emitter;
    }

    public void and(String leftReg, String rightReg, boolean isLong) {
        emitter.emit("and", sized(leftReg, isLong), sized(rightReg, isLong));
    }

    public void or(String leftReg, String rightReg, boolean isLong) {
        emitter.emit("or", sized(leftReg, isLong), sized(rightReg, isLong));
    }

    public void xor(String leftReg, String rightReg, boolean isLong) {
        emitter.emit("xor", sized(leftReg, isLong), sized(rightReg, isLong));
    }

    public void not(String reg, boolean isLong) {
        emitter.emit("not", sized(reg, isLong));
    }

    /**
     * Emits a Java shift into {@code leftReg}. Shift distance goes into CL and
     * is masked to the low 5 bits for int (0..31) or 6 bits for long (0..63).
     */
    public void shift(String operator, String leftReg, String rightReg, boolean isLong) {
        String mnemonic = switch (operator) {
            case "<<" -> "shl";
            case ">>" -> "sar";
            case ">>>" -> "shr";
            default -> throw new AssemblyException("Unsupported shift operator: " + operator);
        };

        emitter.emit("mov", "ecx", RegisterAllocator.reg32(rightReg));
        emitter.emit("and", "ecx", isLong ? "63" : "31");
        emitter.emit(mnemonic, sized(leftReg, isLong), "cl");
    }

    private static String sized(String reg, boolean isLong) {
        return isLong ? RegisterAllocator.reg64(reg) : RegisterAllocator.reg32(reg);
    }
}
