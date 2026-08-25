package compiler.Parser.AST.expressions;

public class ArrayCreationExpression extends Expression {

    private final String elementType;
    private final Expression size;

    public ArrayCreationExpression(
            String elementType,
            Expression size,
            int line,
            int column
    ) {
        super(line, column);
        this.elementType = elementType;
        this.size = size;
    }

    public String getElementType() {
        return elementType;
    }

    public Expression getSize() {
        return size;
    }

    @Override
    public void print(String indent) {
        System.out.println(
                indent + "ArrayCreationExpression: " + elementType
        );

        size.print(indent + "  ");
    }
}