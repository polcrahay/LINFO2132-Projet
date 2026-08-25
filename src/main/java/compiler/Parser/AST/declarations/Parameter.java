package compiler.Parser.AST.declarations;

import compiler.Parser.AST.ASTNode;

public class Parameter extends ASTNode {

    private final String type;
    private final String name;

    public Parameter(String type, String name, int line, int column) {
        super(line, column);
        this.type = type;
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "Parameter: " + type + " " + name);
    }
}