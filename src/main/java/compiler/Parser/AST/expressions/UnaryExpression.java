package compiler.Parser.AST.expressions;

public class UnaryExpression extends Expression {

    private final String operator;
    private final Expression operand;

    public UnaryExpression(
            String operator,
            Expression operand,
            int line,
            int column
    ) {
        super(line, column);

        this.operator = operator;
        this.operand = operand;
    }

    public String getOperator() {
        return operator;
    }

    public Expression getOperand() {
        return operand;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "UnaryExpression: " + operator);

        operand.print(indent + "  ");
    }
}