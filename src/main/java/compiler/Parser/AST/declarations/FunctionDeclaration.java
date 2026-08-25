package compiler.Parser.AST.declarations;

import compiler.Parser.AST.TopLevelNode;
import compiler.Parser.AST.statements.BlockStatement;

import java.util.List;

public class FunctionDeclaration extends Declaration implements TopLevelNode {

    private final String returnType;
    private final String name;
    private final List<Parameter> parameters;
    private final BlockStatement body;

    public FunctionDeclaration(String returnType, String name, List<Parameter> parameters,
                               BlockStatement body, int line, int column) {
        super(line, column);
        this.returnType = returnType;
        this.name = name;
        this.parameters = parameters;
        this.body = body;
    }

    public String getReturnType() {
        return returnType;
    }

    public String getName() {
        return name;
    }

    public List<Parameter> getParameters() {
        return parameters;
    }

    public BlockStatement getBody() {
        return body;
    }

    @Override
    public void print(String indent) {
        String displayedType = returnType == null ? "void" : returnType;
        System.out.println(indent + "FunctionDeclaration: " + displayedType + " " + name);

        if (!parameters.isEmpty()) {
            System.out.println(indent + "  Parameters");

            for (Parameter parameter : parameters) {
                parameter.print(indent + "    ");
            }
        }

        System.out.println(indent + "  Body");
        body.print(indent + "    ");
    }
}