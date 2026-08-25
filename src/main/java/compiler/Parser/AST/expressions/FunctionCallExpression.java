package compiler.Parser.AST.expressions;

import java.util.List;

public class FunctionCallExpression extends Expression {

    private final String functionName;
    private final List<Expression> arguments;

    public FunctionCallExpression(
            String functionName,
            List<Expression> arguments,
            int line,
            int column
    ) {
        super(line, column);
        this.functionName = functionName;
        this.arguments = arguments;
    }

    public String getFunctionName() {
        return functionName;
    }

    public List<Expression> getArguments() {
        return arguments;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "FunctionCallExpression: " + functionName);

        for (Expression argument : arguments) {
            argument.print(indent + "  ");
        }
    }
}