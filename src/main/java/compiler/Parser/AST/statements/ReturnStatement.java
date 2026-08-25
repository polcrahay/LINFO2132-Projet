package compiler.Parser.AST.statements;

import compiler.Parser.AST.expressions.Expression;

public class ReturnStatement extends Statement {

    private final Expression value;

    public ReturnStatement(Expression value, int line, int column) {
        super(line, column);
        this.value = value;
    }

    public Expression getValue() {
        return value;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "ReturnStatement");

        if (value != null) {
            value.print(indent + "  ");
        }
    }
}