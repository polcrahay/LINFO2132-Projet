package compiler.Parser.AST.expressions;

import compiler.Parser.AST.ASTNode;
public abstract class Expression extends ASTNode {

    protected Expression(int line, int column) {
        super(line, column);
    }
}