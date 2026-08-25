package compiler.Parser.AST.statements;

import compiler.Parser.AST.expressions.Expression;

public class AssignmentStatement extends Statement {

    private final Expression target;
    private final Expression value;

    public AssignmentStatement(Expression target, Expression value, int line, int column) {
        super(line, column);
        this.target = target;
        this.value = value;
    }

    public Expression getTarget() {
        return target;
    }

    public Expression getValue() {
        return value;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "AssignmentStatement");

        System.out.println(indent + "  Target");
        target.print(indent + "    ");

        System.out.println(indent + "  Value");
        value.print(indent + "    ");
    }
}