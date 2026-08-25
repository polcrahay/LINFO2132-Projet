package compiler.Semantic;

import java.util.HashMap;
import java.util.Map;

public class Scope {

    private final Scope parent;
    private final Map<String, SymbolInfo> symbols;

    public Scope(Scope parent) {
        this.parent = parent;
        this.symbols = new HashMap<>();
    }

    public Scope getParent() {
        return parent;
    }

    public boolean containsLocal(String name) {
        return symbols.containsKey(name);
    }

    public void declare(SymbolInfo symbol)
            throws SemanticException {

        if (containsLocal(symbol.getName())) {
            throw new SemanticException(
                    "ScopeError",
                    "Identifier '" + symbol.getName()
                            + "' is already declared in this scope",
                    symbol.getLine(),
                    symbol.getColumn()
            );
        }

        symbols.put(
                symbol.getName(),
                symbol
        );
    }

    public SymbolInfo resolve(String name) {

        SymbolInfo local = symbols.get(name);

        if (local != null) {
            return local;
        }

        if (parent != null) {
            return parent.resolve(name);
        }

        return null;
    }
}