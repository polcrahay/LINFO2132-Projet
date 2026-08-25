package compiler.Parser.AST.expressions;

public class BooleanLiteral extends Expression {

    private final boolean value;

    public BooleanLiteral(boolean value, int line, int column) {
        super(line, column);
        this.value = value;
    }

    public boolean getValue() {
        return value;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "BooleanLiteral: " + value);
    }
}