package compiler.Parser.AST.declarations;

import compiler.Parser.AST.TopLevelNode;
import compiler.Parser.AST.expressions.Expression;
import compiler.Parser.AST.statements.Statement;

public class VariableDeclaration extends Statement implements TopLevelNode {

    private final String type;
    private final String name;
    private final Expression initializer;

    public VariableDeclaration(String type, String name, Expression initializer, int line, int column) {
        super(line, column);
        this.type = type;
        this.name = name;
        this.initializer = initializer;
    }

    public String getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public Expression getInitializer() {
        return initializer;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "VariableDeclaration: " + type + " " + name);

        if (initializer != null) {
            System.out.println(indent + "  Initializer");
            initializer.print(indent + "    ");
        }
    }
}