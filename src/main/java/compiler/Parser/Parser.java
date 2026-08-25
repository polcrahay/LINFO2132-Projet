package compiler.Parser;

import compiler.Lexer.Lexer;
import compiler.Lexer.LexerException;
import compiler.Lexer.Symbol;
import compiler.Lexer.SymbolType;
import compiler.Parser.AST.Program;
import compiler.Parser.AST.TopLevelNode;
import compiler.Parser.AST.declarations.*;
import compiler.Parser.AST.expressions.*;
import compiler.Parser.AST.statements.*;

import java.util.ArrayList;
import java.util.List;

public class Parser {

    private final Lexer lexer;
    private Symbol current;
    private Symbol next;

    public Parser(Lexer lexer) throws LexerException {
        this.lexer = lexer;
        current = lexer.getNextSymbol();
        next = lexer.getNextSymbol();
    }

    public Program getAST() throws LexerException, ParserException {
        return parseProgram();
    }

    // Helpers

    private void advance() throws LexerException {
        current = next;
        next = lexer.getNextSymbol();
    }

    private boolean check(SymbolType type) {
        return current.getType() == type;
    }

    private boolean checkText(String text) {
        return current.getTxt().equals(text);
    }

    private boolean nextIsText(String text) {
        return next.getTxt().equals(text);
    }

    private Symbol consume(SymbolType expectedType, String errorMessage) throws LexerException, ParserException {
        if (!check(expectedType)) {
            throw error(errorMessage);
        }

        Symbol consumed = current;
        advance();
        return consumed;
    }

    private Symbol consumeText(String expectedText, String errorMessage) throws LexerException, ParserException {
        if (!checkText(expectedText)) {
            throw error(errorMessage);
        }

        Symbol consumed = current;
        advance();
        return consumed;
    }

    private ParserException error(String message) {
        return new ParserException(
                message + ". Found '" + current.getTxt() + "'",
                current.getLigne(),
                current.getColonne()
        );
    }

    private boolean isTypeStart() {
        return check(SymbolType.TYPE) || check(SymbolType.COLLECTION_NAME);
    }

    // Program and declarations

    private Program parseProgram() throws LexerException, ParserException {
        List<TopLevelNode> elements = new ArrayList<>();
        int startLine = current.getLigne();
        int startColumn = current.getColonne();

        while (!check(SymbolType.END)) {
            elements.add(parseTopLevelNode());
        }

        return new Program(elements, startLine, startColumn);
    }

    private TopLevelNode parseTopLevelNode() throws LexerException, ParserException {
        if (checkText("final")) {
            return parseConstantDeclaration();
        }
        if (checkText("coll")) {
            return parseCollectionDeclaration();
        }
        if (checkText("def")) {
            return parseFunctionDeclaration();
        }
        if (isTypeStart()) {
            return parseVariableDeclaration();
        }

        throw error("Expected declaration at top level");
    }

    private String parseType() throws LexerException, ParserException {
        if (!isTypeStart()) {
            throw error("Expected type");
        }

        String type = current.getTxt();
        advance();

        if (checkText("[")) {
            advance();
            consumeText("]", "Expected ']' in array type");
            type += "[]";
        }

        return type;
    }

    private VariableDeclaration parseVariableDeclaration() throws LexerException, ParserException {
        Symbol start = current;
        String type = parseType();
        Symbol name = consume(SymbolType.ID, "Expected variable name");
        Expression initializer = null;

        if (checkText("=")) {
            advance();
            initializer = parseExpression();
        }

        consumeText(";", "Expected ';' after variable declaration");
        return new VariableDeclaration(type, name.getTxt(), initializer, start.getLigne(), start.getColonne());
    }

    private ConstantDeclaration parseConstantDeclaration() throws LexerException, ParserException {
        Symbol finalKeyword = consumeText("final", "Expected 'final'");
        String type = parseType();
        Symbol name = consume(SymbolType.ID, "Expected constant name");

        consumeText("=", "Expected '=' in constant declaration");
        Expression value = parseExpression();
        consumeText(";", "Expected ';' after constant declaration");

        return new ConstantDeclaration(type, name.getTxt(), value, finalKeyword.getLigne(), finalKeyword.getColonne());
    }

    private CollectionDeclaration parseCollectionDeclaration() throws LexerException, ParserException {
        Symbol collKeyword = consumeText("coll", "Expected 'coll'");
        Symbol name;

        if (check(SymbolType.COLLECTION_NAME)
                || check(SymbolType.ID)
                || check(SymbolType.TYPE)
                || check(SymbolType.KEYWORD)
                || check(SymbolType.BOOL)) {
            name = current;
            advance();
        } else {
            throw error("Expected collection name");
        }

        consumeText("{", "Expected '{' after collection name");
        List<VariableDeclaration> fields = new ArrayList<>();

        while (!checkText("}")) {
            if (check(SymbolType.END)) {
                throw error("Expected '}' before end of file");
            }
            if (!isTypeStart()) {
                throw error("Expected field declaration");
            }

            Symbol fieldStart = current;
            String fieldType = parseType();
            Symbol fieldName = consume(SymbolType.ID, "Expected field name");
            consumeText(";", "Expected ';' after field declaration");

            fields.add(new VariableDeclaration(
                    fieldType,
                    fieldName.getTxt(),
                    null,
                    fieldStart.getLigne(),
                    fieldStart.getColonne()
            ));
        }

        consumeText("}", "Expected '}' after collection declaration");
        return new CollectionDeclaration(name.getTxt(), fields, collKeyword.getLigne(), collKeyword.getColonne());
    }

    private FunctionDeclaration parseFunctionDeclaration() throws LexerException, ParserException {
        Symbol defKeyword = consumeText("def", "Expected 'def'");
        String returnType = null;

        if (isTypeStart()) {
            returnType = parseType();
        }

        Symbol name = consume(SymbolType.ID, "Expected function name");
        consumeText("(", "Expected '(' after function name");

        List<Parameter> parameters = new ArrayList<>();
        if (!checkText(")")) {
            while (true) {
                Symbol parameterStart = current;
                String parameterType = parseType();
                Symbol parameterName = consume(SymbolType.ID, "Expected parameter name");

                parameters.add(new Parameter(
                        parameterType,
                        parameterName.getTxt(),
                        parameterStart.getLigne(),
                        parameterStart.getColonne()
                ));

                if (!checkText(",")) {
                    break;
                }
                advance();
            }
        }

        consumeText(")", "Expected ')' after function parameters");
        BlockStatement body = parseBlock();

        return new FunctionDeclaration(
                returnType,
                name.getTxt(),
                parameters,
                body,
                defKeyword.getLigne(),
                defKeyword.getColonne()
        );
    }

    // Statements

    private BlockStatement parseBlock() throws LexerException, ParserException {
        Symbol openingBrace = consumeText("{", "Expected '{'");
        List<Statement> statements = new ArrayList<>();

        while (!checkText("}")) {
            if (check(SymbolType.END)) {
                throw error("Expected '}' before end of file");
            }
            statements.add(parseStatement());
        }

        consumeText("}", "Expected '}' after block");
        return new BlockStatement(statements, openingBrace.getLigne(), openingBrace.getColonne());
    }

    private Statement parseStatement() throws LexerException, ParserException {
        if (checkText("final")) {
            return parseConstantDeclaration();
        }
        if (check(SymbolType.TYPE)) {
            return parseVariableDeclaration();
        }
        if (check(SymbolType.COLLECTION_NAME) && (next.getType() == SymbolType.ID || nextIsText("["))) {
            return parseVariableDeclaration();
        }
        if (checkText("if")) {
            return parseIfStatement();
        }
        if (checkText("while")) {
            return parseWhileStatement();
        }
        if (checkText("for")) {
            return parseForStatement();
        }
        if (checkText("return")) {
            return parseReturnStatement();
        }
        if (check(SymbolType.ID) || check(SymbolType.COLLECTION_NAME)) {
            return parseExpressionOrAssignmentStatement();
        }

        throw error("Expected statement");
    }

    private Statement parseExpressionOrAssignmentStatement() throws LexerException, ParserException {
        Expression expression = parseExpression();

        if (checkText("=")) {
            if (!isValidAssignmentTarget(expression)) {
                throw new ParserException("Invalid assignment target", expression.getLine(), expression.getColumn());
            }

            Symbol equals = current;
            advance();
            Expression value = parseExpression();
            consumeText(";", "Expected ';' after assignment");

            return new AssignmentStatement(expression, value, equals.getLigne(), equals.getColonne());
        }

        if (!(expression instanceof FunctionCallExpression)) {
            throw new ParserException(
                    "Only a function call can be used as a standalone expression",
                    expression.getLine(),
                    expression.getColumn()
            );
        }

        consumeText(";", "Expected ';' after function call");
        return new ExpressionStatement(expression, expression.getLine(), expression.getColumn());
    }

    private boolean isValidAssignmentTarget(Expression expression) {
        if (expression instanceof IdentifierExpression) {
            return true;
        }
        if (expression instanceof ArrayAccessExpression) {
            return isValidAssignmentTarget(((ArrayAccessExpression) expression).getArray());
        }
        if (expression instanceof FieldAccessExpression) {
            return isValidAssignmentTarget(((FieldAccessExpression) expression).getObject());
        }
        return false;
    }

    private ReturnStatement parseReturnStatement() throws LexerException, ParserException {
        Symbol returnKeyword = consumeText("return", "Expected 'return'");
        Expression value = null;

        if (!checkText(";")) {
            value = parseExpression();
        }

        consumeText(";", "Expected ';' after return");
        return new ReturnStatement(value, returnKeyword.getLigne(), returnKeyword.getColonne());
    }

    private IfStatement parseIfStatement() throws LexerException, ParserException {
        Symbol ifKeyword = consumeText("if", "Expected 'if'");
        consumeText("(", "Expected '(' after 'if'");
        Expression condition = parseExpression();
        consumeText(")", "Expected ')' after if condition");

        BlockStatement thenBlock = parseBlock();
        BlockStatement elseBlock = null;

        if (checkText("else")) {
            advance();
            elseBlock = parseBlock();
        }

        return new IfStatement(condition, thenBlock, elseBlock, ifKeyword.getLigne(), ifKeyword.getColonne());
    }

    private WhileStatement parseWhileStatement() throws LexerException, ParserException {
        Symbol whileKeyword = consumeText("while", "Expected 'while'");
        consumeText("(", "Expected '(' after 'while'");
        Expression condition = parseExpression();
        consumeText(")", "Expected ')' after while condition");
        BlockStatement body = parseBlock();

        return new WhileStatement(condition, body, whileKeyword.getLigne(), whileKeyword.getColonne());
    }

    private ForStatement parseForStatement() throws LexerException, ParserException {
        Symbol forKeyword = consumeText("for", "Expected 'for'");
        consumeText("(", "Expected '(' after 'for'");

        String variableType = null;
        if (isTypeStart()) {
            variableType = parseType();
        }

        Symbol variable = consume(SymbolType.ID, "Expected loop variable");
        consumeText(";", "Expected ';' after loop variable");

        Expression start = parseExpression();
        consumeText("->", "Expected '->' in for range");
        Expression end = parseExpression();
        consumeText(";", "Expected ';' after for range");
        Expression update = parseExpression();
        consumeText(")", "Expected ')' after for arguments");
        BlockStatement body = parseBlock();

        return new ForStatement(
                variableType,
                variable.getTxt(),
                start,
                end,
                update,
                body,
                forKeyword.getLigne(),
                forKeyword.getColonne()
        );
    }

    // Expressions

    private Expression parseExpression() throws LexerException, ParserException {
        return parseLogical();
    }

    private Expression parseLogical() throws LexerException, ParserException {
        Expression left = parseComparison();

        while (checkText("&&") || checkText("||")) {
            Symbol operator = current;
            advance();
            Expression right = parseComparison();
            left = new BinaryExpression(left, operator.getTxt(), right, operator.getLigne(), operator.getColonne());
        }

        return left;
    }

    private Expression parseComparison() throws LexerException, ParserException {
        Expression left = parseAdditive();

        while (checkText("==") || checkText("=/=") || checkText("<") || checkText(">")
                || checkText("<=") || checkText(">=")) {
            Symbol operator = current;
            advance();
            Expression right = parseAdditive();
            left = new BinaryExpression(left, operator.getTxt(), right, operator.getLigne(), operator.getColonne());
        }

        return left;
    }

    private Expression parseAdditive() throws LexerException, ParserException {
        Expression left = parseMultiplicative();

        while (checkText("+") || checkText("-")) {
            Symbol operator = current;
            advance();
            Expression right = parseMultiplicative();
            left = new BinaryExpression(left, operator.getTxt(), right, operator.getLigne(), operator.getColonne());
        }

        return left;
    }

    private Expression parseMultiplicative() throws LexerException, ParserException {
        Expression left = parseUnary();

        while (checkText("*") || checkText("/") || checkText("%")) {
            Symbol operator = current;
            advance();
            Expression right = parseUnary();
            left = new BinaryExpression(left, operator.getTxt(), right, operator.getLigne(), operator.getColonne());
        }

        return left;
    }

    private Expression parseUnary() throws LexerException, ParserException {
        if (checkText("-")) {
            Symbol operator = current;
            advance();
            Expression operand = parseUnary();
            return new UnaryExpression("-", operand, operator.getLigne(), operator.getColonne());
        }

        if (checkText("not")) {
            Symbol operator = current;
            advance();
            consumeText("(", "Expected '(' after 'not'");
            Expression operand = parseExpression();
            consumeText(")", "Expected ')' after expression in 'not'");
            return new UnaryExpression("not", operand, operator.getLigne(), operator.getColonne());
        }

        return parsePostfix();
    }

    private Expression parsePostfix() throws LexerException, ParserException {
        Expression expression = parsePrimary();

        while (true) {
            if (checkText("[")) {
                Symbol bracket = current;
                advance();
                Expression index = parseExpression();
                consumeText("]", "Expected ']' after array index");
                expression = new ArrayAccessExpression(expression, index, bracket.getLigne(), bracket.getColonne());
                continue;
            }

            if (checkText(".")) {
                Symbol dot = current;
                advance();
                Symbol field = consume(SymbolType.ID, "Expected field name after '.'");
                expression = new FieldAccessExpression(expression, field.getTxt(), dot.getLigne(), dot.getColonne());
                continue;
            }

            break;
        }

        return expression;
    }

    private Expression parsePrimary() throws LexerException, ParserException {
        if (check(SymbolType.INT)) {
            Symbol symbol = current;
            advance();
            return new IntegerLiteral((Integer) symbol.getContent(), symbol.getLigne(), symbol.getColonne());
        }

        if (check(SymbolType.FLOAT)) {
            Symbol symbol = current;
            advance();
            return new FloatLiteral((Float) symbol.getContent(), symbol.getLigne(), symbol.getColonne());
        }

        if (check(SymbolType.STRING)) {
            Symbol symbol = current;
            advance();
            return new StringLiteral((String) symbol.getContent(), symbol.getLigne(), symbol.getColonne());
        }

        if (check(SymbolType.BOOL)) {
            Symbol symbol = current;
            advance();
            return new BooleanLiteral((Boolean) symbol.getContent(), symbol.getLigne(), symbol.getColonne());
        }

        if (check(SymbolType.ID)) {
            Symbol identifier = current;
            advance();

            if (checkText("(")) {
                List<Expression> arguments = parseArguments();
                return new FunctionCallExpression(
                        identifier.getTxt(), arguments, identifier.getLigne(), identifier.getColonne()
                );
            }

            return new IdentifierExpression(identifier.getTxt(), identifier.getLigne(), identifier.getColonne());
        }

        if (check(SymbolType.COLLECTION_NAME) && nextIsText("(")) {
            Symbol collection = current;
            advance();
            List<Expression> arguments = parseArguments();
            return new CollectionConstructorExpression(
                    collection.getTxt(), arguments, collection.getLigne(), collection.getColonne()
            );
        }

        if ((check(SymbolType.TYPE) || check(SymbolType.COLLECTION_NAME)) && nextIsText("ARRAY")) {
            return parseArrayCreation();
        }

        if (checkText("(")) {
            advance();
            Expression expression = parseExpression();
            consumeText(")", "Expected ')' after expression");
            return expression;
        }

        throw error("Expected expression");
    }

    private List<Expression> parseArguments() throws LexerException, ParserException {
        List<Expression> arguments = new ArrayList<>();
        consumeText("(", "Expected '('");

        if (checkText(")")) {
            advance();
            return arguments;
        }

        while (true) {
            arguments.add(parseExpression());
            if (!checkText(",")) {
                break;
            }
            advance();
        }

        consumeText(")", "Expected ')' after arguments");
        return arguments;
    }

    private Expression parseArrayCreation() throws LexerException, ParserException {
        Symbol typeSymbol = current;
        String elementType = current.getTxt();
        advance();

        consumeText("ARRAY", "Expected ARRAY after element type");
        consumeText("[", "Expected '[' after ARRAY");
        Expression size = parseExpression();
        consumeText("]", "Expected ']' after array size");

        return new ArrayCreationExpression(elementType, size, typeSymbol.getLigne(), typeSymbol.getColonne());
    }
}