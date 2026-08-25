package compiler.Parser.AST.declarations;

import compiler.Parser.AST.ASTNode;

public abstract class Declaration extends ASTNode {

    protected Declaration(int line, int column) {
        super(line, column);
    }
}
