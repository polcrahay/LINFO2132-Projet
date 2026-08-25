package compiler.Parser.AST.expressions;

public class FloatLiteral extends Expression {

    private final float value;

    public FloatLiteral(float value, int line, int column) {
        super(line, column);
        this.value = value;
    }

    public float getValue() {
        return value;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "FloatLiteral: " + value);
    }
}