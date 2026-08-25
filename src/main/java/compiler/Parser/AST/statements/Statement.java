package compiler.Parser.AST.statements;

import compiler.Parser.AST.ASTNode;

public abstract class Statement extends ASTNode {

    protected Statement(int line, int column) {
        super(line, column);
    }
}