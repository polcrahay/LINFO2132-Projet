package compiler.Parser.AST.declarations;

import compiler.Parser.AST.TopLevelNode;

import java.util.List;

public class CollectionDeclaration extends Declaration implements TopLevelNode {

    private final String name;
    private final List<VariableDeclaration> fields;

    public CollectionDeclaration(String name, List<VariableDeclaration> fields, int line, int column) {
        super(line, column);
        this.name = name;
        this.fields = fields;
    }

    public String getName() {
        return name;
    }

    public List<VariableDeclaration> getFields() {
        return fields;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "CollectionDeclaration: " + name);

        for (VariableDeclaration field : fields) {
            field.print(indent + "  ");
        }
    }
}