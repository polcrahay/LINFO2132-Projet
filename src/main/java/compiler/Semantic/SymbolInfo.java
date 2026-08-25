package compiler.Semantic;

public class SymbolInfo {

    private final String name;
    private final String type;
    private final SymbolKind kind;
    private final int line;
    private final int column;

    public SymbolInfo(
            String name,
            String type,
            SymbolKind kind,
            int line,
            int column
    ) {
        this.name = name;
        this.type = type;
        this.kind = kind;
        this.line = line;
        this.column = column;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public SymbolKind getKind() {
        return kind;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }
}