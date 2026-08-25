package compiler.Parser.AST.statements;

import compiler.Parser.AST.expressions.Expression;

public class WhileStatement extends Statement {

    private final Expression condition;
    private final BlockStatement body;

    public WhileStatement(Expression condition, BlockStatement body, int line, int column) {
        super(line, column);
        this.condition = condition;
        this.body = body;
    }

    public Expression getCondition() {
        return condition;
    }

    public BlockStatement getBody() {
        return body;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "WhileStatement");

        System.out.println(indent + "  Condition");
        condition.print(indent + "    ");

        System.out.println(indent + "  Body");
        body.print(indent + "    ");
    }
}