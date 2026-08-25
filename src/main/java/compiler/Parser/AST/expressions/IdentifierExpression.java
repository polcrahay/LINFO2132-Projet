package compiler.Parser.AST.expressions;

public class IdentifierExpression extends Expression {

    private final String name;

    public IdentifierExpression(String name, int line, int column) {
        super(line, column);
        this.name = name;
    }

    public String getName() {
        return name;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "IdentifierExpression: " + name);
    }
}