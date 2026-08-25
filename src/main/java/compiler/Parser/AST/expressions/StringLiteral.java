package compiler.Parser.AST.expressions;

public class StringLiteral extends Expression {

    private final String value;

    public StringLiteral(String value, int line, int column) {
        super(line, column);
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    @Override
    public void print(String indent) {
        System.out.println(
                indent + "StringLiteral: \"" + escapeForDisplay(value) + "\""
        );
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