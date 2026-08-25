package compiler.Parser.AST.expressions;

public class BinaryExpression extends Expression {

    private final Expression left;
    private final String operator;
    private final Expression right;

    public BinaryExpression(
            Expression left,
            String operator,
            Expression right,
            int line,
            int column
    ) {
        super(line, column);

        this.left = left;
        this.operator = operator;
        this.right = right;
    }

    public Expression getLeft() {
        return left;
    }

    public String getOperator() {
        return operator;
    }

    public Expression getRight() {
        return right;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "BinaryExpression: " + operator);

        left.print(indent + "  ");
        right.print(indent + "  ");
    }
}