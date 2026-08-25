package compiler.Parser.AST.expressions;

import java.util.List;

public class CollectionConstructorExpression extends Expression {

    private final String collectionName;
    private final List<Expression> arguments;

    public CollectionConstructorExpression(
            String collectionName,
            List<Expression> arguments,
            int line,
            int column
    ) {
        super(line, column);
        this.collectionName = collectionName;
        this.arguments = arguments;
    }

    public String getCollectionName() {
        return collectionName;
    }

    public List<Expression> getArguments() {
        return arguments;
    }

    @Override
    public void print(String indent) {
        System.out.println(
                indent + "CollectionConstructorExpression: " + collectionName
        );

        for (Expression argument : arguments) {
            argument.print(indent + "  ");
        }
    }
}