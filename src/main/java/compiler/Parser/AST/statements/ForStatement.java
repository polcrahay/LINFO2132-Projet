package compiler.Parser.AST.statements;

import compiler.Parser.AST.expressions.Expression;

public class ForStatement extends Statement {

    private final String variableType;
    private final String variableName;
    private final Expression start;
    private final Expression end;
    private final Expression update;
    private final BlockStatement body;

    public ForStatement(String variableType, String variableName, Expression start, Expression end,
                        Expression update, BlockStatement body, int line, int column) {
        super(line, column);
        this.variableType = variableType;
        this.variableName = variableName;
        this.start = start;
        this.end = end;
        this.update = update;
        this.body = body;
    }

    public String getVariableType() {
        return variableType;
    }

    public String getVariableName() {
        return variableName;
    }

    public Expression getStart() {
        return start;
    }

    public Expression getEnd() {
        return end;
    }

    public Expression getUpdate() {
        return update;
    }

    public BlockStatement getBody() {
        return body;
    }

    @Override
    public void print(String indent) {
        String declaration = variableType == null ? variableName : variableType + " " + variableName;
        System.out.println(indent + "ForStatement: " + declaration);

        System.out.println(indent + "  Start");
        start.print(indent + "    ");

        System.out.println(indent + "  End");
        end.print(indent + "    ");

        System.out.println(indent + "  Update");
        update.print(indent + "    ");

        System.out.println(indent + "  Body");
        body.print(indent + "    ");
    }
}