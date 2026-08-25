package compiler.Parser.AST.expressions;

public class IntegerLiteral extends Expression {

    private final int value;

    public IntegerLiteral(int value, int line, int column) {
        super(line, column);
        this.value = value;
    }

    public int getValue() {
        return value;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "IntegerLiteral: " + value);
    }
}