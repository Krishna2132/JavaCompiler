package rkcc.compiler.codegen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import rkcc.compiler.types.IntegerType;

/** Allocates one static .bss slot per declared variable, respecting block scopes. */
public class MemoryAllocator {
    private final List<Map<String, String>> scopes = new ArrayList<>();
    private final Map<String, IntegerType> labelTypes = new LinkedHashMap<>();
    private final Map<String, String> rootVariables = new LinkedHashMap<>();
    private int suffixCounter = 1;

    public MemoryAllocator() {
        enterScope();
    }

    public void enterScope() {
        scopes.add(new HashMap<>());
    }

    public void exitScope() {
        if (scopes.size() <= 1) {
            throw new AssemblyException("Cannot exit root scope");
        }
        scopes.remove(scopes.size() - 1);
    }

    public String declare(String name, IntegerType type) {
        if (name == null || name.isBlank()) {
            throw new AssemblyException("Variable name must not be blank");
        }
        if (type == null) {
            throw new AssemblyException("Variable type must not be null for: " + name);
        }
        Map<String, String> currentScope = scopes.get(scopes.size() - 1);
        if (currentScope.containsKey(name)) {
            throw new AssemblyException("Variable already declared in current scope: " + name);
        }

        String sanitized = sanitizeNasmIdentifier(name);
        String label = "v_" + sanitized;
        if (labelTypes.containsKey(label)) {
            label = "v_" + sanitized + "_" + (suffixCounter++);
        }
        currentScope.put(name, label);
        labelTypes.put(label, type);
        if (scopes.size() == 1) {
            rootVariables.put(name, label);
        }
        return label;
    }

    public String lookupLabel(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            String label = scopes.get(i).get(name);
            if (label != null) {
                return label;
            }
        }
        throw new AssemblyException("Undeclared variable: " + name);
    }

    public IntegerType lookupType(String name) {
        return labelTypes.get(lookupLabel(name));
    }

    public String operand(String name) {
        String label = lookupLabel(name);
        IntegerType type = labelTypes.get(label);
        String size = switch (type) {
            case BYTE -> "byte";
            case SHORT, CHAR -> "word";
            case INT -> "dword";
            case LONG -> "qword";
        };
        return size + " [" + label + "]";
    }

    public Map<String, String> getRootVariables() {
        return rootVariables;
    }

    public IntegerType getTypeByLabel(String label) {
        return labelTypes.get(label);
    }

    private static String sanitizeNasmIdentifier(String name) {
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if ((ch >= 'a' && ch <= 'z')
                    || (ch >= 'A' && ch <= 'Z')
                    || (ch >= '0' && ch <= '9')
                    || ch == '_') {
                sb.append(ch);
            } else {
                sb.append("_u").append(Integer.toHexString(ch)).append('_');
            }
        }
        return sb.toString();
    }

    public void emitBss(AssemblyEmitter emitter) {
        for (Map.Entry<String, IntegerType> entry : labelTypes.entrySet()) {
            String label = entry.getKey();
            switch (entry.getValue()) {
                case BYTE -> emitter.raw("    " + label + ": resb 1");
                case SHORT, CHAR -> {
                    emitter.raw("    alignb 2");
                    emitter.raw("    " + label + ": resw 1");
                }
                case INT -> {
                    emitter.raw("    alignb 4");
                    emitter.raw("    " + label + ": resd 1");
                }
                case LONG -> {
                    emitter.raw("    alignb 8");
                    emitter.raw("    " + label + ": resq 1");
                }
            }
        }
    }
}
