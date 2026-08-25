package compiler.Parser.AST.statements;

import java.util.List;

public class BlockStatement extends Statement {

    private final List<Statement> statements;

    public BlockStatement(List<Statement> statements, int line, int column) {
        super(line, column);
        this.statements = statements;
    }

    public List<Statement> getStatements() {
        return statements;
    }

    @Override
    public void print(String indent) {
        System.out.println(indent + "BlockStatement");

        for (Statement statement : statements) {
            statement.print(indent + "  ");
        }
    }
}