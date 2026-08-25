package compiler.Parser.AST.statements;

import compiler.Parser.AST.expressions.Expression;

public class IfStatement extends Statement {

    private final Expression condition;
    private final BlockStatement thenBlock;
    private final BlockStatement elseBlock;

    public IfStatement(Expression condition, BlockStatement thenBlock, BlockStatement elseBlock, int line, int column) {
        super(line, column);
        this.condition = condition;
        this.thenBlock = thenBlock;
        this.elseBlock = elseBlock;
    }

    public Expression getCondition() {
        return condition;
    }

    public BlockStatement getThenBlock() {
        return thenBlock;
    }

    public BlockStatement getElseBlock() {
        return elseBlock;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "IfStatement");

        System.out.println(indent + "  Condition");
        condition.print(indent + "    ");

        System.out.println(indent + "  Then");
        thenBlock.print(indent + "    ");

        if (elseBlock != null) {
            System.out.println(indent + "  Else");
            elseBlock.print(indent + "    ");
        }
    }
}