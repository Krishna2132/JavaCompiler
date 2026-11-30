package rkcc.compiler.codegen;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Collects NASM assembly lines and writes the final .asm file. */
public class AssemblyEmitter {
    private final List<String> lines = new ArrayList<>();
    private int labelCounter = 0;

    public void section(String name) {
        lines.add("section " + name);
    }

    public void label(String name) {
        lines.add(name + ":");
    }

    public void comment(String text) {
        lines.add("    ; " + text);
    }

    public void blank() {
        lines.add("");
    }

    public void raw(String line) {
        lines.add(line);
    }

    public void append(AssemblyEmitter other) {
        lines.addAll(other.lines);
    }

    public void emit(String op) {
        lines.add("    " + op);
    }

    public void emit(String op, String operand1) {
        lines.add("    " + op + " " + operand1);
    }

    public void emit(String op, String operand1, String operand2) {
        lines.add("    " + op + " " + operand1 + ", " + operand2);
    }

    /** Generates a unique local label so branches inside different expressions never collide. */
    public String newLabel(String prefix) {
        return ".L_" + prefix + "_" + (labelCounter++);
    }

    public List<String> getLines() {
        return Collections.unmodifiableList(lines);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }

    public void writeTo(Path file) {
        try {
            Files.writeString(file, toString());
        } catch (IOException e) {
            throw new AssemblyException("Failed to write assembly file: " + file, e);
        }
    }
}
