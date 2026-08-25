package compiler.Parser.AST.expressions;

public class FieldAccessExpression extends Expression {

    private final Expression object;
    private final String fieldName;

    public FieldAccessExpression(
            Expression object,
            String fieldName,
            int line,
            int column
    ) {
        super(line, column);
        this.object = object;
        this.fieldName = fieldName;
    }

    public Expression getObject() {
        return object;
    }

    public String getFieldName() {
        return fieldName;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "FieldAccessExpression: " + fieldName);

        object.print(indent + "  ");
    }
}