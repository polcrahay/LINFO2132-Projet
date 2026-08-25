package compiler.Parser.AST.declarations;

import compiler.Parser.AST.TopLevelNode;
import compiler.Parser.AST.expressions.Expression;
import compiler.Parser.AST.statements.Statement;

public class ConstantDeclaration extends Statement implements TopLevelNode {

    private final String type;
    private final String name;
    private final Expression value;

    public ConstantDeclaration(String type, String name, Expression value, int line, int column) {
        super(line, column);
        this.type = type;
        this.name = name;
        this.value = value;
    }

    public String getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public Expression getValue() {
        return value;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "ConstantDeclaration: " + type + " " + name);
        value.print(indent + "  ");
    }
}