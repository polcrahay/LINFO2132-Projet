package compiler.Lexer;


public class Symbol {
    private final SymbolType type;
    private final String txt;
    private final Object content;
    private final int ligne;
    private final int colonne;;

    public Symbol(SymbolType type, String txt, Object content, int ligne, int colonne){
        this.type = type;
        this.txt = txt;
        this.content = content;
        this.ligne = ligne;
        this.colonne = colonne;
    }
    public Symbol(SymbolType type, String txt, int ligne, int colonne) {
        this(type, txt, null, ligne, colonne);
    }

    public SymbolType getType() {
        return type;
    }

    public String getTxt() {
        return txt;
    }

    public Object getContent() {
        return content;
    }

    public int getLigne() {
        return ligne;
    }

    public int getColonne() {
        return colonne;
    }

    @Override
    public String toString() {
        if (type == SymbolType.STRING) {
            return type + ":" + escapeForDisplay(txt);
        }

        return type + ":" + txt;
    }

    private String escapeForDisplay(String value) {
        StringBuilder result = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '\n':
                    result.append("\\n");
                    break;

                case '\r':
                    result.append("\\r");
                    break;

                case '\t':
                    result.append("\\t");
                    break;

                case '\\':
                    result.append("\\\\");
                    break;

                case '"':
                    result.append("\\\"");
                    break;

                default:
                    result.append(c);
            }
        }

        return result.toString();
    }
    }

