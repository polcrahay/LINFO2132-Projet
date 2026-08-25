package compiler.Parser.AST.expressions;

public class ArrayAccessExpression extends Expression {

    private final Expression array;
    private final Expression index;

    public ArrayAccessExpression(
            Expression array,
            Expression index,
            int line,
            int column
    ) {
        super(line, column);
        this.array = array;
        this.index = index;
    }

    public Expression getArray() {
        return array;
    }

    public Expression getIndex() {
        return index;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "ArrayAccessExpression");

        array.print(indent + "  ");
        index.print(indent + "  ");
    }
}