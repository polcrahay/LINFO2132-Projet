package compiler.Parser.AST;

import java.util.List;

public class Program extends ASTNode {

    private final List<TopLevelNode> elements;

    public Program(List<TopLevelNode> elements, int line, int column) {
        super(line, column);
        this.elements = elements;
    }

    public List<TopLevelNode> getElements() {
        return elements;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "Program");

        for (TopLevelNode element : elements) {
            element.print(indent + "  ");
        }
    }
}