package compiler.Semantic;

import compiler.Parser.AST.Program;
import compiler.Parser.AST.TopLevelNode;
import compiler.Parser.AST.declarations.*;
import compiler.Parser.AST.expressions.*;
import compiler.Parser.AST.statements.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class SemanticAnalyzer {

    // Données internes

    private final Program program;
    private final Scope globalScope;
    private Scope currentScope;
    private FunctionDeclaration currentFunction;

    private final Map<String, FunctionDeclaration> functions;
    private final Map<String, CollectionDeclaration> collections;

    private static final Set<String> RESERVED_NAMES = new HashSet<>();

    static {
        RESERVED_NAMES.add("INT");
        RESERVED_NAMES.add("FLOAT");
        RESERVED_NAMES.add("BOOL");
        RESERVED_NAMES.add("STRING");

        RESERVED_NAMES.add("final");
        RESERVED_NAMES.add("coll");
        RESERVED_NAMES.add("def");
        RESERVED_NAMES.add("for");
        RESERVED_NAMES.add("while");
        RESERVED_NAMES.add("if");
        RESERVED_NAMES.add("else");
        RESERVED_NAMES.add("return");
        RESERVED_NAMES.add("not");
        RESERVED_NAMES.add("ARRAY");

        RESERVED_NAMES.add("true");
        RESERVED_NAMES.add("false");
    }

    public SemanticAnalyzer(Program program) throws SemanticException {
        this.program = program;
        globalScope = new Scope(null);
        currentScope = globalScope;
        currentFunction = null;
        functions = new HashMap<>();
        collections = new HashMap<>();
        registerBuiltins();
    }

    // Analyse principale

    public void analyze() throws SemanticException {
        registerCollections();
        validateCollections();
        registerFunctions();
        validateFunctionSignatures();
        analyzeGlobalDeclarations();
        analyzeFunctions();
    }

    // Enregistrement global

    private void registerBuiltins() throws SemanticException {
        declareBuiltin("read_INT", "INT");
        declareBuiltin("read_FLOAT", "FLOAT");
        declareBuiltin("read_STRING", "STRING");
        declareBuiltin("print_INT", null);
        declareBuiltin("print_FLOAT", null);
        declareBuiltin("print", null);
        declareBuiltin("println", null);
        declareBuiltin("str", "STRING");
        declareBuiltin("length", "INT");
        declareBuiltin("floor", "INT");
        declareBuiltin("ceil", "INT");
    }

    private void declareBuiltin(String name, String returnType) throws SemanticException {
        globalScope.declare(new SymbolInfo(name, returnType, SymbolKind.BUILTIN_FUNCTION, 0, 0));
    }

    private void registerCollections() throws SemanticException {
        for (TopLevelNode element : program.getElements()) {
            if (!(element instanceof CollectionDeclaration)) {
                continue;
            }

            CollectionDeclaration collection = (CollectionDeclaration) element;
            String name = collection.getName();

            if (name.isEmpty() || name.charAt(0) < 'A' || name.charAt(0) > 'Z') {
                throw new SemanticException(
                        "CollectionError",
                        "Collection name '" + name + "' must begin with a capital letter",
                        collection.getLine(),
                        collection.getColumn()
                );
            }

            if (RESERVED_NAMES.contains(name)) {
                throw new SemanticException(
                        "CollectionError",
                        "Collection name '" + name + "' is reserved",
                        collection.getLine(),
                        collection.getColumn()
                );
            }

            if (globalScope.containsLocal(name)) {
                throw new SemanticException(
                        "CollectionError",
                        "Name '" + name + "' is already defined",
                        collection.getLine(),
                        collection.getColumn()
                );
            }

            collections.put(name, collection);
            globalScope.declare(new SymbolInfo(
                    name, name, SymbolKind.COLLECTION, collection.getLine(), collection.getColumn()
            ));
        }
    }

    private void registerFunctions() throws SemanticException {
        for (TopLevelNode element : program.getElements()) {
            if (!(element instanceof FunctionDeclaration)) {
                continue;
            }

            FunctionDeclaration function = (FunctionDeclaration) element;
            String name = function.getName();

            if (globalScope.containsLocal(name)) {
                throw new SemanticException(
                        "ScopeError",
                        "Name '" + name + "' is already defined",
                        function.getLine(),
                        function.getColumn()
                );
            }

            functions.put(name, function);
            globalScope.declare(new SymbolInfo(
                    name,
                    function.getReturnType(),
                    SymbolKind.FUNCTION,
                    function.getLine(),
                    function.getColumn()
            ));
        }
    }

    // Types

    private boolean isPrimitiveType(String type) {
        return type != null && (type.equals("INT") || type.equals("FLOAT") || type.equals("BOOL") || type.equals("STRING"));
    }

    private boolean isKnownType(String type) {
        if (type == null) {
            return false;
        }

        if (type.endsWith("[]")) {
            String elementType = type.substring(0, type.length() - 2);
            return isPrimitiveType(elementType) || collections.containsKey(elementType);
        }

        return isPrimitiveType(type) || collections.containsKey(type);
    }

    private boolean isAssignable(String expectedType, String actualType) {
        if (expectedType == null || actualType == null) {
            return expectedType == actualType;
        }
        if (expectedType.equals(actualType)) {
            return true;
        }
        return expectedType.equals("FLOAT") && actualType.equals("INT");
    }

    private boolean isNumeric(String type) {
        return type != null && (type.equals("INT") || type.equals("FLOAT"));
    }

    private String printableType(String type) {
        return type == null ? "no value" : type;
    }

    // Expressions

    private String getExpressionType(Expression expression) throws SemanticException {
        if (expression instanceof IntegerLiteral) {
            return "INT";
        }
        if (expression instanceof FloatLiteral) {
            return "FLOAT";
        }
        if (expression instanceof StringLiteral) {
            return "STRING";
        }
        if (expression instanceof BooleanLiteral) {
            return "BOOL";
        }

        if (expression instanceof IdentifierExpression) {
            return getIdentifierType((IdentifierExpression) expression);
        }
        if (expression instanceof BinaryExpression) {
            return getBinaryExpressionType((BinaryExpression) expression);
        }
        if (expression instanceof UnaryExpression) {
            return getUnaryExpressionType((UnaryExpression) expression);
        }
        if (expression instanceof FunctionCallExpression) {
            return getFunctionCallType((FunctionCallExpression) expression);
        }
        if (expression instanceof CollectionConstructorExpression) {
            return getCollectionConstructorType((CollectionConstructorExpression) expression);
        }
        if (expression instanceof ArrayCreationExpression) {
            return getArrayCreationType((ArrayCreationExpression) expression);
        }
        if (expression instanceof ArrayAccessExpression) {
            return getArrayAccessType((ArrayAccessExpression) expression);
        }
        if (expression instanceof FieldAccessExpression) {
            return getFieldAccessType((FieldAccessExpression) expression);
        }

        throw new SemanticException(
                "TypeError",
                "Unknown expression type",
                expression.getLine(),
                expression.getColumn()
        );
    }

    private String getIdentifierType(IdentifierExpression identifier) throws SemanticException {
        SymbolInfo symbol = currentScope.resolve(identifier.getName());

        if (symbol == null) {
            throw new SemanticException(
                    "ScopeError",
                    "Identifier '" + identifier.getName() + "' is not declared",
                    identifier.getLine(),
                    identifier.getColumn()
            );
        }

        if (symbol.getKind() == SymbolKind.FUNCTION
                || symbol.getKind() == SymbolKind.BUILTIN_FUNCTION
                || symbol.getKind() == SymbolKind.COLLECTION) {
            throw new SemanticException(
                    "ScopeError",
                    "Name '" + identifier.getName() + "' cannot be used as a value",
                    identifier.getLine(),
                    identifier.getColumn()
            );
        }

        return symbol.getType();
    }

    private String getBinaryExpressionType(BinaryExpression expression) throws SemanticException {
        String leftType = getExpressionType(expression.getLeft());
        String rightType = getExpressionType(expression.getRight());
        String operator = expression.getOperator();

        if (leftType == null || rightType == null) {
            throw new SemanticException(
                    "OperatorError",
                    "Operator '" + operator + "' cannot use an expression with no value",
                    expression.getLine(),
                    expression.getColumn()
            );
        }

        if (operator.equals("+") || operator.equals("-") || operator.equals("*") || operator.equals("/")) {
            if (operator.equals("+") && leftType.equals("STRING") && rightType.equals("STRING")) {
                return "STRING";
            }

            if (!isNumeric(leftType) || !isNumeric(rightType)) {
                throw operatorError(expression, operator, leftType, rightType);
            }

            return leftType.equals("FLOAT") || rightType.equals("FLOAT") ? "FLOAT" : "INT";
        }

        if (operator.equals("%")) {
            if (!leftType.equals("INT") || !rightType.equals("INT")) {
                throw operatorError(expression, operator, leftType, rightType);
            }
            return "INT";
        }

        if (operator.equals("<") || operator.equals(">") || operator.equals("<=") || operator.equals(">=")) {
            if (!isNumeric(leftType) || !isNumeric(rightType)) {
                throw operatorError(expression, operator, leftType, rightType);
            }
            return "BOOL";
        }

        if (operator.equals("==") || operator.equals("=/=")) {
            if (isNumeric(leftType) && isNumeric(rightType)) {
                return "BOOL";
            }

            if (leftType.equals(rightType) && (leftType.equals("BOOL") || leftType.equals("STRING"))) {
                return "BOOL";
            }

            throw operatorError(expression, operator, leftType, rightType);
        }

        if (operator.equals("&&") || operator.equals("||")) {
            if (!leftType.equals("BOOL") || !rightType.equals("BOOL")) {
                throw operatorError(expression, operator, leftType, rightType);
            }
            return "BOOL";
        }

        throw new SemanticException(
                "OperatorError",
                "Unknown binary operator '" + operator + "'",
                expression.getLine(),
                expression.getColumn()
        );
    }

    private SemanticException operatorError(BinaryExpression expression, String operator, String leftType, String rightType) {
        return new SemanticException(
                "OperatorError",
                "Operator '" + operator + "' cannot be applied to " + leftType + " and " + rightType,
                expression.getLine(),
                expression.getColumn()
        );
    }

    private String getUnaryExpressionType(UnaryExpression expression) throws SemanticException {
        String operandType = getExpressionType(expression.getOperand());

        if (operandType == null) {
            throw new SemanticException(
                    "OperatorError",
                    "Unary operator '" + expression.getOperator() + "' cannot use an expression with no value",
                    expression.getLine(),
                    expression.getColumn()
            );
        }

        if (expression.getOperator().equals("-")) {
            if (!isNumeric(operandType)) {
                throw new SemanticException(
                        "OperatorError",
                        "Unary '-' requires INT or FLOAT, found " + operandType,
                        expression.getLine(),
                        expression.getColumn()
                );
            }
            return operandType;
        }

        if (expression.getOperator().equals("not")) {
            if (!operandType.equals("BOOL")) {
                throw new SemanticException(
                        "OperatorError",
                        "'not' requires BOOL, found " + operandType,
                        expression.getLine(),
                        expression.getColumn()
                );
            }
            return "BOOL";
        }

        throw new SemanticException(
                "OperatorError",
                "Unknown unary operator '" + expression.getOperator() + "'",
                expression.getLine(),
                expression.getColumn()
        );
    }

    // Function calls

    private String getFunctionCallType(FunctionCallExpression call) throws SemanticException {
        String name = call.getFunctionName();
        SymbolInfo symbol = currentScope.resolve(name);

        if (symbol == null) {
            throw new SemanticException(
                    "ScopeError",
                    "Function '" + name + "' is not declared",
                    call.getLine(),
                    call.getColumn()
            );
        }

        if (symbol.getKind() == SymbolKind.BUILTIN_FUNCTION) {
            return getBuiltinCallType(call);
        }

        if (symbol.getKind() != SymbolKind.FUNCTION) {
            throw new SemanticException(
                    "ScopeError",
                    "'" + name + "' is not a function",
                    call.getLine(),
                    call.getColumn()
            );
        }

        FunctionDeclaration function = functions.get(name);

        if (call.getArguments().size() != function.getParameters().size()) {
            throw new SemanticException(
                    "ArgumentError",
                    "Function '" + name + "' expects " + function.getParameters().size()
                            + " argument(s), found " + call.getArguments().size(),
                    call.getLine(),
                    call.getColumn()
            );
        }

        for (int i = 0; i < call.getArguments().size(); i++) {
            Expression argument = call.getArguments().get(i);
            String actualType = getExpressionType(argument);
            String expectedType = function.getParameters().get(i).getType();

            if (!isAssignable(expectedType, actualType)) {
                throw new SemanticException(
                        "ArgumentError",
                        "Argument " + (i + 1) + " of function '" + name + "' expects "
                                + expectedType + ", found " + actualType,
                        argument.getLine(),
                        argument.getColumn()
                );
            }
        }

        return function.getReturnType();
    }

    private String getBuiltinCallType(FunctionCallExpression call) throws SemanticException {
        String name = call.getFunctionName();
        int argumentCount = call.getArguments().size();

        if (name.equals("read_INT")) {
            requireArgumentCount(call, 0);
            return "INT";
        }
        if (name.equals("read_FLOAT")) {
            requireArgumentCount(call, 0);
            return "FLOAT";
        }
        if (name.equals("read_STRING")) {
            requireArgumentCount(call, 0);
            return "STRING";
        }

        if (name.equals("print_INT")) {
            requireArgumentCount(call, 1);
            String type = getExpressionType(call.getArguments().get(0));
            if (!type.equals("INT")) {
                throw builtinArgumentError(call, "INT", type);
            }
            return null;
        }

        if (name.equals("print_FLOAT")) {
            requireArgumentCount(call, 1);
            String type = getExpressionType(call.getArguments().get(0));
            if (!isAssignable("FLOAT", type)) {
                throw builtinArgumentError(call, "FLOAT", type);
            }
            return null;
        }

        if (name.equals("print") || name.equals("println")) {
            if (argumentCount > 1) {
                throw new SemanticException(
                        "ArgumentError",
                        "Function '" + name + "' accepts at most one argument",
                        call.getLine(),
                        call.getColumn()
                );
            }

            if (argumentCount == 1) {
                String type = getExpressionType(call.getArguments().get(0));
                if (!isPrimitiveType(type)) {
                    throw new SemanticException(
                            "ArgumentError",
                            "Function '" + name + "' cannot print type " + type,
                            call.getLine(),
                            call.getColumn()
                    );
                }
            }
            return null;
        }

        if (name.equals("str")) {
            requireArgumentCount(call, 1);
            String type = getExpressionType(call.getArguments().get(0));
            if (!type.equals("INT")) {
                throw builtinArgumentError(call, "INT", type);
            }
            return "STRING";
        }

        if (name.equals("length")) {
            requireArgumentCount(call, 1);
            String type = getExpressionType(call.getArguments().get(0));
            if (!type.equals("STRING") && !type.endsWith("[]")) {
                throw new SemanticException(
                        "ArgumentError",
                        "length expects STRING or ARRAY, found " + type,
                        call.getLine(),
                        call.getColumn()
                );
            }
            return "INT";
        }

        if (name.equals("floor") || name.equals("ceil")) {
            requireArgumentCount(call, 1);
            String type = getExpressionType(call.getArguments().get(0));
            if (!type.equals("FLOAT")) {
                throw builtinArgumentError(call, "FLOAT", type);
            }
            return "INT";
        }

        throw new SemanticException(
                "ScopeError",
                "Unknown built-in function '" + name + "'",
                call.getLine(),
                call.getColumn()
        );
    }

    private void requireArgumentCount(FunctionCallExpression call, int expected) throws SemanticException {
        if (call.getArguments().size() != expected) {
            throw new SemanticException(
                    "ArgumentError",
                    "Function '" + call.getFunctionName() + "' expects " + expected
                            + " argument(s), found " + call.getArguments().size(),
                    call.getLine(),
                    call.getColumn()
            );
        }
    }

    private SemanticException builtinArgumentError(FunctionCallExpression call, String expected, String actual) {
        return new SemanticException(
                "ArgumentError",
                "Function '" + call.getFunctionName() + "' expects " + expected + ", found " + actual,
                call.getLine(),
                call.getColumn()
        );
    }

    // Collections and arrays

    private String getCollectionConstructorType(CollectionConstructorExpression expression) throws SemanticException {
        String name = expression.getCollectionName();
        CollectionDeclaration collection = collections.get(name);

        if (collection == null) {
            throw new SemanticException(
                    "CollectionError",
                    "Unknown collection '" + name + "'",
                    expression.getLine(),
                    expression.getColumn()
            );
        }

        if (expression.getArguments().size() != collection.getFields().size()) {
            throw new SemanticException(
                    "ArgumentError",
                    "Collection '" + name + "' expects " + collection.getFields().size()
                            + " argument(s), found " + expression.getArguments().size(),
                    expression.getLine(),
                    expression.getColumn()
            );
        }

        for (int i = 0; i < expression.getArguments().size(); i++) {
            Expression argument = expression.getArguments().get(i);
            String actualType = getExpressionType(argument);
            String expectedType = collection.getFields().get(i).getType();

            if (!isAssignable(expectedType, actualType)) {
                throw new SemanticException(
                        "ArgumentError",
                        "Argument " + (i + 1) + " of collection '" + name + "' expects "
                                + expectedType + ", found " + actualType,
                        argument.getLine(),
                        argument.getColumn()
                );
            }
        }

        return name;
    }

    private String getArrayCreationType(ArrayCreationExpression expression) throws SemanticException {
        String elementType = expression.getElementType();

        if (!isKnownType(elementType)) {
            throw new SemanticException(
                    "TypeError",
                    "Unknown ARRAY element type '" + elementType + "'",
                    expression.getLine(),
                    expression.getColumn()
            );
        }

        String sizeType = getExpressionType(expression.getSize());
        if (!sizeType.equals("INT")) {
            throw new SemanticException(
                    "TypeError",
                    "ARRAY size must be INT, found " + sizeType,
                    expression.getSize().getLine(),
                    expression.getSize().getColumn()
            );
        }

        return elementType + "[]";
    }

    private String getArrayAccessType(ArrayAccessExpression expression) throws SemanticException {
        String targetType = getExpressionType(expression.getArray());
        String indexType = getExpressionType(expression.getIndex());

        if (!indexType.equals("INT")) {
            throw new SemanticException(
                    "TypeError",
                    "Index must be INT, found " + indexType,
                    expression.getIndex().getLine(),
                    expression.getIndex().getColumn()
            );
        }

        if (targetType.endsWith("[]")) {
            return targetType.substring(0, targetType.length() - 2);
        }
        if (targetType.equals("STRING")) {
            return "INT";
        }

        throw new SemanticException(
                "TypeError",
                "Type " + targetType + " cannot be indexed",
                expression.getLine(),
                expression.getColumn()
        );
    }

    private String getFieldAccessType(FieldAccessExpression expression) throws SemanticException {
        String objectType = getExpressionType(expression.getObject());
        CollectionDeclaration collection = collections.get(objectType);

        if (collection == null) {
            throw new SemanticException(
                    "TypeError",
                    "Type " + objectType + " has no fields",
                    expression.getLine(),
                    expression.getColumn()
            );
        }

        for (VariableDeclaration field : collection.getFields()) {
            if (field.getName().equals(expression.getFieldName())) {
                return field.getType();
            }
        }

        throw new SemanticException(
                "TypeError",
                "Collection '" + objectType + "' has no field '" + expression.getFieldName() + "'",
                expression.getLine(),
                expression.getColumn()
        );
    }

    // Validation

    private void validateCollections() throws SemanticException {
        for (CollectionDeclaration collection : collections.values()) {
            Set<String> fieldNames = new HashSet<>();

            for (VariableDeclaration field : collection.getFields()) {
                if (!isKnownType(field.getType())) {
                    throw new SemanticException(
                            "CollectionError",
                            "Unknown type '" + field.getType() + "' for field '" + field.getName() + "'",
                            field.getLine(),
                            field.getColumn()
                    );
                }

                if (!fieldNames.add(field.getName())) {
                    throw new SemanticException(
                            "CollectionError",
                            "Field '" + field.getName() + "' is declared more than once in collection '"
                                    + collection.getName() + "'",
                            field.getLine(),
                            field.getColumn()
                    );
                }
            }
        }
    }

    private void validateFunctionSignatures() throws SemanticException {
        for (FunctionDeclaration function : functions.values()) {
            if (function.getReturnType() != null && !isKnownType(function.getReturnType())) {
                throw new SemanticException(
                        "TypeError",
                        "Unknown return type '" + function.getReturnType() + "' for function '" + function.getName() + "'",
                        function.getLine(),
                        function.getColumn()
                );
            }

            for (Parameter parameter : function.getParameters()) {
                if (!isKnownType(parameter.getType())) {
                    throw new SemanticException(
                            "TypeError",
                            "Unknown parameter type '" + parameter.getType() + "'",
                            parameter.getLine(),
                            parameter.getColumn()
                    );
                }
            }
        }
    }

    // Déclarations et scopes

    private void analyzeGlobalDeclarations() throws SemanticException {
        currentScope = globalScope;

        for (TopLevelNode element : program.getElements()) {
            if (element instanceof ConstantDeclaration) {
                analyzeConstantDeclaration((ConstantDeclaration) element);
            } else if (element instanceof VariableDeclaration) {
                analyzeVariableDeclaration((VariableDeclaration) element);
            }
        }
    }

    private void analyzeVariableDeclaration(VariableDeclaration declaration) throws SemanticException {
        if (!isKnownType(declaration.getType())) {
            throw new SemanticException(
                    "TypeError",
                    "Unknown type '" + declaration.getType() + "'",
                    declaration.getLine(),
                    declaration.getColumn()
            );
        }

        if (currentScope.containsLocal(declaration.getName())) {
            throw new SemanticException(
                    "ScopeError",
                    "Identifier '" + declaration.getName() + "' is already declared in this scope",
                    declaration.getLine(),
                    declaration.getColumn()
            );
        }

        if (declaration.getInitializer() != null) {
            String actualType = getExpressionType(declaration.getInitializer());
            if (!isAssignable(declaration.getType(), actualType)) {
                throw new SemanticException(
                        "TypeError",
                        "Cannot initialize variable '" + declaration.getName() + "' of type "
                                + declaration.getType() + " with " + printableType(actualType),
                        declaration.getLine(),
                        declaration.getColumn()
                );
            }
        }

        currentScope.declare(new SymbolInfo(
                declaration.getName(),
                declaration.getType(),
                SymbolKind.VARIABLE,
                declaration.getLine(),
                declaration.getColumn()
        ));
    }

    private void analyzeConstantDeclaration(ConstantDeclaration declaration) throws SemanticException {
        if (!isKnownType(declaration.getType())) {
            throw new SemanticException(
                    "TypeError",
                    "Unknown constant type '" + declaration.getType() + "'",
                    declaration.getLine(),
                    declaration.getColumn()
            );
        }

        if (currentScope.containsLocal(declaration.getName())) {
            throw new SemanticException(
                    "ScopeError",
                    "Identifier '" + declaration.getName() + "' is already declared in this scope",
                    declaration.getLine(),
                    declaration.getColumn()
            );
        }

        String actualType = getExpressionType(declaration.getValue());
        if (!isAssignable(declaration.getType(), actualType)) {
            throw new SemanticException(
                    "TypeError",
                    "Constant '" + declaration.getName() + "' expects " + declaration.getType()
                            + ", found " + printableType(actualType),
                    declaration.getLine(),
                    declaration.getColumn()
            );
        }

        currentScope.declare(new SymbolInfo(
                declaration.getName(),
                declaration.getType(),
                SymbolKind.CONSTANT,
                declaration.getLine(),
                declaration.getColumn()
        ));
    }

    private void analyzeFunctions() throws SemanticException {
        for (TopLevelNode element : program.getElements()) {
            if (element instanceof FunctionDeclaration) {
                analyzeFunction((FunctionDeclaration) element);
            }
        }
    }

    private void analyzeFunction(FunctionDeclaration function) throws SemanticException {
        currentFunction = function;
        Scope previousScope = currentScope;
        currentScope = new Scope(globalScope);

        for (Parameter parameter : function.getParameters()) {
            currentScope.declare(new SymbolInfo(
                    parameter.getName(),
                    parameter.getType(),
                    SymbolKind.PARAMETER,
                    parameter.getLine(),
                    parameter.getColumn()
            ));
        }

        analyzeBlock(function.getBody(), false);
        currentScope = previousScope;
        currentFunction = null;
    }

    private void analyzeBlock(BlockStatement block, boolean createScope) throws SemanticException {
        Scope previousScope = currentScope;

        if (createScope) {
            currentScope = new Scope(currentScope);
        }

        for (Statement statement : block.getStatements()) {
            analyzeStatement(statement);
        }

        if (createScope) {
            currentScope = previousScope;
        }
    }

    // Statements

    private void analyzeStatement(Statement statement) throws SemanticException {
        if (statement instanceof VariableDeclaration) {
            analyzeVariableDeclaration((VariableDeclaration) statement);
            return;
        }
        if (statement instanceof ConstantDeclaration) {
            analyzeConstantDeclaration((ConstantDeclaration) statement);
            return;
        }
        if (statement instanceof AssignmentStatement) {
            analyzeAssignment((AssignmentStatement) statement);
            return;
        }
        if (statement instanceof ExpressionStatement) {
            getExpressionType(((ExpressionStatement) statement).getExpression());
            return;
        }
        if (statement instanceof ReturnStatement) {
            analyzeReturn((ReturnStatement) statement);
            return;
        }
        if (statement instanceof IfStatement) {
            analyzeIf((IfStatement) statement);
            return;
        }
        if (statement instanceof WhileStatement) {
            analyzeWhile((WhileStatement) statement);
            return;
        }
        if (statement instanceof ForStatement) {
            analyzeFor((ForStatement) statement);
            return;
        }
        if (statement instanceof BlockStatement) {
            analyzeBlock((BlockStatement) statement, true);
            return;
        }

        throw new SemanticException(
                "SemanticError",
                "Unknown statement type",
                statement.getLine(),
                statement.getColumn()
        );
    }

    private void analyzeAssignment(AssignmentStatement assignment) throws SemanticException {
        if (assignment.getTarget() instanceof IdentifierExpression) {
            IdentifierExpression identifier = (IdentifierExpression) assignment.getTarget();
            SymbolInfo symbol = currentScope.resolve(identifier.getName());

            if (symbol != null && symbol.getKind() == SymbolKind.CONSTANT) {
                throw new SemanticException(
                        "TypeError",
                        "Cannot assign to constant '" + identifier.getName() + "'",
                        identifier.getLine(),
                        identifier.getColumn()
                );
            }
        }

        String targetType = getExpressionType(assignment.getTarget());
        String valueType = getExpressionType(assignment.getValue());

        if (!isAssignable(targetType, valueType)) {
            throw new SemanticException(
                    "TypeError",
                    "Cannot assign " + printableType(valueType) + " to " + printableType(targetType),
                    assignment.getLine(),
                    assignment.getColumn()
            );
        }
    }

    private void analyzeIf(IfStatement statement) throws SemanticException {
        String conditionType = getExpressionType(statement.getCondition());

        if (!"BOOL".equals(conditionType)) {
            throw new SemanticException(
                    "MissingConditionError",
                    "if condition must be BOOL, found " + printableType(conditionType),
                    statement.getCondition().getLine(),
                    statement.getCondition().getColumn()
            );
        }

        analyzeBlock(statement.getThenBlock(), true);
        if (statement.getElseBlock() != null) {
            analyzeBlock(statement.getElseBlock(), true);
        }
    }

    private void analyzeWhile(WhileStatement statement) throws SemanticException {
        String conditionType = getExpressionType(statement.getCondition());

        if (!"BOOL".equals(conditionType)) {
            throw new SemanticException(
                    "MissingConditionError",
                    "while condition must be BOOL, found " + printableType(conditionType),
                    statement.getCondition().getLine(),
                    statement.getCondition().getColumn()
            );
        }

        analyzeBlock(statement.getBody(), true);
    }

    private void analyzeReturn(ReturnStatement statement) throws SemanticException {
        String expectedType = currentFunction.getReturnType();

        if (expectedType == null) {
            if (statement.getValue() != null) {
                throw new SemanticException(
                        "ReturnError",
                        "Function '" + currentFunction.getName() + "' must not return a value",
                        statement.getLine(),
                        statement.getColumn()
                );
            }
            return;
        }

        if (statement.getValue() == null) {
            throw new SemanticException(
                    "ReturnError",
                    "Function '" + currentFunction.getName() + "' must return " + expectedType,
                    statement.getLine(),
                    statement.getColumn()
            );
        }

        String actualType = getExpressionType(statement.getValue());
        if (!isAssignable(expectedType, actualType)) {
            throw new SemanticException(
                    "ReturnError",
                    "Function '" + currentFunction.getName() + "' must return " + expectedType
                            + ", found " + printableType(actualType),
                    statement.getLine(),
                    statement.getColumn()
            );
        }
    }

    private void analyzeFor(ForStatement statement) throws SemanticException {
        Scope previousScope = currentScope;
        currentScope = new Scope(currentScope);
        String loopType;

        if (statement.getVariableType() != null) {
            loopType = statement.getVariableType();

            if (!isKnownType(loopType)) {
                throw new SemanticException(
                        "TypeError",
                        "Unknown loop variable type '" + loopType + "'",
                        statement.getLine(),
                        statement.getColumn()
                );
            }

            currentScope.declare(new SymbolInfo(
                    statement.getVariableName(),
                    loopType,
                    SymbolKind.VARIABLE,
                    statement.getLine(),
                    statement.getColumn()
            ));
        } else {
            SymbolInfo variable = currentScope.resolve(statement.getVariableName());

            if (variable == null) {
                throw new SemanticException(
                        "ScopeError",
                        "Loop variable '" + statement.getVariableName() + "' is not declared",
                        statement.getLine(),
                        statement.getColumn()
                );
            }

            loopType = variable.getType();
        }

        String startType = getExpressionType(statement.getStart());
        String endType = getExpressionType(statement.getEnd());
        String updateType = getExpressionType(statement.getUpdate());

        if (!isNumeric(loopType) || !isNumeric(startType) || !isNumeric(endType) || !isNumeric(updateType)) {
            throw new SemanticException(
                    "TypeError",
                    "for loop requires numeric values",
                    statement.getLine(),
                    statement.getColumn()
            );
        }

        analyzeBlock(statement.getBody(), true);
        currentScope = previousScope;
    }
}