package compiler.Parser.AST.statements;

import compiler.Parser.AST.expressions.Expression;

public class ExpressionStatement extends Statement {

    private final Expression expression;

    public ExpressionStatement(Expression expression, int line, int column) {
        super(line, column);
        this.expression = expression;
    }

    public Expression getExpression() {
        return expression;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "ExpressionStatement");
        expression.print(indent + "  ");
    }
}