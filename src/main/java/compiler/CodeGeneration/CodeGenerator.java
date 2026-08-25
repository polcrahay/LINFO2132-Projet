package compiler.CodeGeneration;

import compiler.Parser.AST.Program;
import compiler.Parser.AST.TopLevelNode;
import compiler.Parser.AST.declarations.*;
import compiler.Parser.AST.expressions.*;
import compiler.Parser.AST.statements.*;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public class CodeGenerator implements Opcodes {

    // Données internes

    private final Program program;
    private final Map<String, FunctionDeclaration> functions = new HashMap<>();
    private final Map<String, CollectionDeclaration> collections = new HashMap<>();
    private final Map<String, GlobalVariable> globalVariables = new HashMap<>();
    private final Map<String, LocalVariable> localVariables = new HashMap<>();

    private int nextLocalSlot;
    private String className;
    private FunctionDeclaration currentFunction;

    private static class LocalVariable {
        private final int slot;
        private final String type;

        public LocalVariable(int slot, String type) {
            this.slot = slot;
            this.type = type;
        }

        public int getSlot() {
            return slot;
        }

        public String getType() {
            return type;
        }
    }

    private static class GlobalVariable {
        private final String type;
        private final boolean constant;

        public GlobalVariable(String type, boolean constant) {
            this.type = type;
            this.constant = constant;
        }

        public String getType() {
            return type;
        }

        public boolean isConstant() {
            return constant;
        }
    }

    public CodeGenerator(Program program) {
        this.program = program;

        for (TopLevelNode element : program.getElements()) {
            if (element instanceof FunctionDeclaration) {
                FunctionDeclaration function = (FunctionDeclaration) element;
                functions.put(function.getName(), function);
            } else if (element instanceof CollectionDeclaration) {
                CollectionDeclaration collection = (CollectionDeclaration) element;
                collections.put(collection.getName(), collection);
            } else if (element instanceof VariableDeclaration) {
                VariableDeclaration variable = (VariableDeclaration) element;
                globalVariables.put(variable.getName(), new GlobalVariable(variable.getType(), false));
            } else if (element instanceof ConstantDeclaration) {
                ConstantDeclaration constant = (ConstantDeclaration) element;
                globalVariables.put(constant.getName(), new GlobalVariable(constant.getType(), true));
            }
        }
    }

    // Génération principale

    public void generate(String targetFile) throws CodeGenerationException, IOException {
        Path outputPath = Path.of(targetFile);
        className = getClassName(outputPath);
        FunctionDeclaration mainFunction = findMainFunction();

        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8, ACC_PUBLIC | ACC_SUPER, className, null, "java/lang/Object", null);

        generateGlobalFields(writer);
        generateDefaultConstructor(writer);
        generateStaticInitializer(writer);
        generateFunctions(writer);
        generateMain(writer, mainFunction);
        writer.visitEnd();

        Path parent = outputPath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Files.write(outputPath, writer.toByteArray());
        generateCollectionClasses(outputPath);
    }

    private String getClassName(Path outputPath) throws CodeGenerationException {
        String fileName = outputPath.getFileName().toString();
        if (!fileName.endsWith(".class")) {
            throw new CodeGenerationException("Target file must end with .class");
        }

        String result = fileName.substring(0, fileName.length() - ".class".length());
        if (result.isEmpty()) {
            throw new CodeGenerationException("Invalid target class name");
        }
        return result;
    }

    private FunctionDeclaration findMainFunction() throws CodeGenerationException {
        for (TopLevelNode element : program.getElements()) {
            if (!(element instanceof FunctionDeclaration)) {
                continue;
            }

            FunctionDeclaration function = (FunctionDeclaration) element;
            if (!function.getName().equals("main")) {
                continue;
            }
            if (function.getReturnType() != null) {
                throw new CodeGenerationException("main must not return a value");
            }
            if (!function.getParameters().isEmpty()) {
                throw new CodeGenerationException("main must not have parameters");
            }
            return function;
        }

        throw new CodeGenerationException("No main function found");
    }

    // Classe principale

    private void generateGlobalFields(ClassWriter writer) throws CodeGenerationException {
        writer.visitField(ACC_PRIVATE | ACC_STATIC | ACC_FINAL, "$reader", "Ljava/io/BufferedReader;", null, null).visitEnd();

        for (TopLevelNode element : program.getElements()) {
            if (element instanceof VariableDeclaration) {
                VariableDeclaration variable = (VariableDeclaration) element;
                writer.visitField(ACC_PUBLIC | ACC_STATIC, variable.getName(), getJvmDescriptor(variable.getType()), null, null).visitEnd();
            } else if (element instanceof ConstantDeclaration) {
                ConstantDeclaration constant = (ConstantDeclaration) element;
                writer.visitField(ACC_PUBLIC | ACC_STATIC | ACC_FINAL, constant.getName(), getJvmDescriptor(constant.getType()), null, null).visitEnd();
            }
        }
    }

    private void generateDefaultConstructor(ClassWriter writer) {
        MethodVisitor method = writer.visitMethod(ACC_PUBLIC, "<init>", "()V", null, null);
        method.visitCode();
        method.visitVarInsn(ALOAD, 0);
        method.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        method.visitInsn(RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    private void generateStaticInitializer(ClassWriter writer) throws CodeGenerationException {
        MethodVisitor method = writer.visitMethod(ACC_STATIC, "<clinit>", "()V", null, null);
        method.visitCode();

        localVariables.clear();
        nextLocalSlot = 0;
        currentFunction = null;

        method.visitTypeInsn(NEW, "java/io/BufferedReader");
        method.visitInsn(DUP);
        method.visitTypeInsn(NEW, "java/io/InputStreamReader");
        method.visitInsn(DUP);
        method.visitFieldInsn(GETSTATIC, "java/lang/System", "in", "Ljava/io/InputStream;");
        method.visitMethodInsn(INVOKESPECIAL, "java/io/InputStreamReader", "<init>", "(Ljava/io/InputStream;)V", false);
        method.visitMethodInsn(INVOKESPECIAL, "java/io/BufferedReader", "<init>", "(Ljava/io/Reader;)V", false);
        method.visitFieldInsn(PUTSTATIC, className, "$reader", "Ljava/io/BufferedReader;");

        for (TopLevelNode element : program.getElements()) {
            if (element instanceof ConstantDeclaration) {
                ConstantDeclaration constant = (ConstantDeclaration) element;
                String descriptor = generateExpression(method, constant.getValue());
                if (constant.getType().equals("FLOAT") && descriptor.equals("I")) {
                    method.visitInsn(I2F);
                }
                method.visitFieldInsn(PUTSTATIC, className, constant.getName(), getJvmDescriptor(constant.getType()));
            } else if (element instanceof VariableDeclaration) {
                VariableDeclaration variable = (VariableDeclaration) element;
                if (variable.getInitializer() == null) {
                    continue;
                }

                String descriptor = generateExpression(method, variable.getInitializer());
                if (variable.getType().equals("FLOAT") && descriptor.equals("I")) {
                    method.visitInsn(I2F);
                }
                method.visitFieldInsn(PUTSTATIC, className, variable.getName(), getJvmDescriptor(variable.getType()));
            }
        }

        method.visitInsn(RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    // Fonctions

    private void generateFunctions(ClassWriter writer) throws CodeGenerationException {
        for (TopLevelNode element : program.getElements()) {
            if (!(element instanceof FunctionDeclaration)) {
                continue;
            }

            FunctionDeclaration function = (FunctionDeclaration) element;
            if (!function.getName().equals("main")) {
                generateFunction(writer, function);
            }
        }
    }

    private void generateFunction(ClassWriter writer, FunctionDeclaration function) throws CodeGenerationException {
        currentFunction = function;
        MethodVisitor method = writer.visitMethod(ACC_PUBLIC | ACC_STATIC, function.getName(), getFunctionDescriptor(function), null, null);
        method.visitCode();

        localVariables.clear();
        nextLocalSlot = 0;

        for (Parameter parameter : function.getParameters()) {
            localVariables.put(parameter.getName(), new LocalVariable(nextLocalSlot, parameter.getType()));
            nextLocalSlot++;
        }

        for (Statement statement : function.getBody().getStatements()) {
            generateStatement(method, statement);
        }

        if (function.getReturnType() == null) {
            method.visitInsn(RETURN);
        }

        method.visitMaxs(0, 0);
        method.visitEnd();
        currentFunction = null;
    }

    private String getFunctionDescriptor(FunctionDeclaration function) throws CodeGenerationException {
        StringBuilder descriptor = new StringBuilder("(");
        for (Parameter parameter : function.getParameters()) {
            descriptor.append(getJvmDescriptor(parameter.getType()));
        }
        descriptor.append(")");
        descriptor.append(function.getReturnType() == null ? "V" : getJvmDescriptor(function.getReturnType()));
        return descriptor.toString();
    }

    private void generateMain(ClassWriter writer, FunctionDeclaration mainFunction) throws CodeGenerationException {
        currentFunction = mainFunction;
        MethodVisitor method = writer.visitMethod(ACC_PUBLIC | ACC_STATIC, "main", "([Ljava/lang/String;)V", null, null);
        method.visitCode();

        localVariables.clear();
        nextLocalSlot = 1;

        for (Statement statement : mainFunction.getBody().getStatements()) {
            generateStatement(method, statement);
        }

        method.visitInsn(RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        currentFunction = null;
    }

    // Statements

    private void generateStatement(MethodVisitor method, Statement statement) throws CodeGenerationException {
        if (statement instanceof VariableDeclaration) {
            generateVariableDeclaration(method, (VariableDeclaration) statement);
            return;
        }
        if (statement instanceof ConstantDeclaration) {
            generateLocalConstantDeclaration(method, (ConstantDeclaration) statement);
            return;
        }
        if (statement instanceof AssignmentStatement) {
            generateAssignment(method, (AssignmentStatement) statement);
            return;
        }
        if (statement instanceof ExpressionStatement) {
            Expression expression = ((ExpressionStatement) statement).getExpression();
            if (expression instanceof FunctionCallExpression) {
                generateFunctionCall(method, (FunctionCallExpression) expression);
                return;
            }
            throw new CodeGenerationException("Expression statement not supported: " + expression.getClass().getSimpleName());
        }
        if (statement instanceof ReturnStatement) {
            generateReturn(method, (ReturnStatement) statement);
            return;
        }
        if (statement instanceof IfStatement) {
            generateIf(method, (IfStatement) statement);
            return;
        }
        if (statement instanceof WhileStatement) {
            generateWhile(method, (WhileStatement) statement);
            return;
        }
        if (statement instanceof ForStatement) {
            generateFor(method, (ForStatement) statement);
            return;
        }
        if (statement instanceof BlockStatement) {
            generateNestedBlock(method, (BlockStatement) statement);
            return;
        }

        throw new CodeGenerationException("Statement not supported: " + statement.getClass().getSimpleName());
    }

    private void generateNestedBlock(MethodVisitor method, BlockStatement block) throws CodeGenerationException {
        Map<String, LocalVariable> previousVariables = new HashMap<>(localVariables);
        for (Statement statement : block.getStatements()) {
            generateStatement(method, statement);
        }
        localVariables.clear();
        localVariables.putAll(previousVariables);
    }

    private void generateVariableDeclaration(MethodVisitor method, VariableDeclaration declaration) throws CodeGenerationException {
        int slot = nextLocalSlot++;
        localVariables.put(declaration.getName(), new LocalVariable(slot, declaration.getType()));

        if (declaration.getInitializer() == null) {
            return;
        }

        String descriptor = generateExpression(method, declaration.getInitializer());
        if (declaration.getType().equals("FLOAT") && descriptor.equals("I")) {
            method.visitInsn(I2F);
        }
        method.visitVarInsn(getStoreInstruction(declaration.getType()), slot);
    }

    private void generateLocalConstantDeclaration(MethodVisitor method, ConstantDeclaration declaration) throws CodeGenerationException {
        int slot = nextLocalSlot++;
        localVariables.put(declaration.getName(), new LocalVariable(slot, declaration.getType()));

        String descriptor = generateExpression(method, declaration.getValue());
        if (declaration.getType().equals("FLOAT") && descriptor.equals("I")) {
            method.visitInsn(I2F);
        }
        method.visitVarInsn(getStoreInstruction(declaration.getType()), slot);
    }

    private void generateAssignment(MethodVisitor method, AssignmentStatement assignment) throws CodeGenerationException {
        if (assignment.getTarget() instanceof ArrayAccessExpression) {
            generateArrayAssignment(method, (ArrayAccessExpression) assignment.getTarget(), assignment.getValue());
            return;
        }
        if (assignment.getTarget() instanceof FieldAccessExpression) {
            generateFieldAssignment(method, (FieldAccessExpression) assignment.getTarget(), assignment.getValue());
            return;
        }
        if (!(assignment.getTarget() instanceof IdentifierExpression)) {
            throw new CodeGenerationException("Assignment target not supported: " + assignment.getTarget().getClass().getSimpleName());
        }

        IdentifierExpression identifier = (IdentifierExpression) assignment.getTarget();
        LocalVariable local = localVariables.get(identifier.getName());

        if (local != null) {
            String descriptor = generateExpression(method, assignment.getValue());
            if (local.getType().equals("FLOAT") && descriptor.equals("I")) {
                method.visitInsn(I2F);
            }
            method.visitVarInsn(getStoreInstruction(local.getType()), local.getSlot());
            return;
        }

        GlobalVariable global = globalVariables.get(identifier.getName());
        if (global == null) {
            throw new CodeGenerationException("Unknown variable: " + identifier.getName());
        }
        if (global.isConstant()) {
            throw new CodeGenerationException("Cannot assign to constant: " + identifier.getName());
        }

        String descriptor = generateExpression(method, assignment.getValue());
        if (global.getType().equals("FLOAT") && descriptor.equals("I")) {
            method.visitInsn(I2F);
        }
        method.visitFieldInsn(PUTSTATIC, className, identifier.getName(), getJvmDescriptor(global.getType()));
    }

    private void generateArrayAssignment(MethodVisitor method, ArrayAccessExpression target, Expression value) throws CodeGenerationException {
        String arrayType = getExpressionLanguageType(target.getArray());
        if (arrayType.equals("STRING")) {
            throw new CodeGenerationException("STRING elements cannot be assigned");
        }
        if (!arrayType.endsWith("[]")) {
            throw new CodeGenerationException("Assignment target is not an ARRAY");
        }

        String elementType = arrayType.substring(0, arrayType.length() - 2);
        generateExpression(method, target.getArray());

        String indexDescriptor = generateExpression(method, target.getIndex());
        if (!indexDescriptor.equals("I")) {
            throw new CodeGenerationException("ARRAY index must be INT");
        }

        String valueDescriptor = generateExpression(method, value);
        if (elementType.equals("FLOAT") && valueDescriptor.equals("I")) {
            method.visitInsn(I2F);
        }

        if (elementType.equals("INT")) {
            method.visitInsn(IASTORE);
        } else if (elementType.equals("BOOL")) {
            method.visitInsn(BASTORE);
        } else if (elementType.equals("FLOAT")) {
            method.visitInsn(FASTORE);
        } else {
            method.visitInsn(AASTORE);
        }
    }

    private void generateFieldAssignment(MethodVisitor method, FieldAccessExpression target, Expression value) throws CodeGenerationException {
        String objectType = getExpressionLanguageType(target.getObject());
        String fieldType = getCollectionFieldType(objectType, target.getFieldName());

        generateExpression(method, target.getObject());
        String descriptor = generateExpression(method, value);
        if (fieldType.equals("FLOAT") && descriptor.equals("I")) {
            method.visitInsn(I2F);
        }
        method.visitFieldInsn(PUTFIELD, objectType, target.getFieldName(), getJvmDescriptor(fieldType));
    }

    private void generateReturn(MethodVisitor method, ReturnStatement statement) throws CodeGenerationException {
        if (statement.getValue() == null) {
            method.visitInsn(RETURN);
            return;
        }
        if (currentFunction == null || currentFunction.getReturnType() == null) {
            throw new CodeGenerationException("Cannot return a value from a void function");
        }

        String descriptor = generateExpression(method, statement.getValue());
        String returnType = currentFunction.getReturnType();
        if (returnType.equals("FLOAT") && descriptor.equals("I")) {
            method.visitInsn(I2F);
        }
        method.visitInsn(getReturnInstruction(returnType));
    }

    // Contrôle de flux

    private void generateIf(MethodVisitor method, IfStatement statement) throws CodeGenerationException {
        Label elseLabel = new Label();
        Label endLabel = new Label();

        generateExpression(method, statement.getCondition());
        method.visitJumpInsn(IFEQ, elseLabel);
        generateNestedBlock(method, statement.getThenBlock());

        if (statement.getElseBlock() != null) {
            method.visitJumpInsn(GOTO, endLabel);
            method.visitLabel(elseLabel);
            generateNestedBlock(method, statement.getElseBlock());
            method.visitLabel(endLabel);
        } else {
            method.visitLabel(elseLabel);
        }
    }

    private void generateWhile(MethodVisitor method, WhileStatement statement) throws CodeGenerationException {
        Label startLabel = new Label();
        Label endLabel = new Label();

        method.visitLabel(startLabel);
        generateExpression(method, statement.getCondition());
        method.visitJumpInsn(IFEQ, endLabel);
        generateNestedBlock(method, statement.getBody());
        method.visitJumpInsn(GOTO, startLabel);
        method.visitLabel(endLabel);
    }

    private void generateFor(MethodVisitor method, ForStatement statement) throws CodeGenerationException {
        Map<String, LocalVariable> previousVariables = new HashMap<>(localVariables);
        LocalVariable loopVariable;
        String loopType;

        if (statement.getVariableType() != null) {
            loopType = statement.getVariableType();
            int slot = nextLocalSlot++;
            loopVariable = new LocalVariable(slot, loopType);
            localVariables.put(statement.getVariableName(), loopVariable);
        } else {
            loopVariable = localVariables.get(statement.getVariableName());
            if (loopVariable == null) {
                throw new CodeGenerationException("For-loop variable must currently be local: " + statement.getVariableName());
            }
            loopType = loopVariable.getType();
        }

        String startDescriptor = generateExpression(method, statement.getStart());
        if (loopType.equals("FLOAT") && startDescriptor.equals("I")) {
            method.visitInsn(I2F);
        }
        method.visitVarInsn(getStoreInstruction(loopType), loopVariable.getSlot());

        Label conditionLabel = new Label();
        Label endLabel = new Label();
        method.visitLabel(conditionLabel);
        method.visitVarInsn(getLoadInstruction(loopType), loopVariable.getSlot());

        String endDescriptor = generateExpression(method, statement.getEnd());
        if (loopType.equals("FLOAT")) {
            if (endDescriptor.equals("I")) {
                method.visitInsn(I2F);
            }
            method.visitInsn(FCMPG);
            method.visitJumpInsn(IFGE, endLabel);
        } else if (loopType.equals("INT")) {
            if (!endDescriptor.equals("I")) {
                throw new CodeGenerationException("INT for-loop bound must be INT");
            }
            method.visitJumpInsn(IF_ICMPGE, endLabel);
        } else {
            throw new CodeGenerationException("Unsupported for-loop type: " + loopType);
        }

        generateNestedBlock(method, statement.getBody());

        String updateDescriptor = generateExpression(method, statement.getUpdate());
        if (loopType.equals("FLOAT") && updateDescriptor.equals("I")) {
            method.visitInsn(I2F);
        }
        method.visitVarInsn(getStoreInstruction(loopType), loopVariable.getSlot());
        method.visitJumpInsn(GOTO, conditionLabel);
        method.visitLabel(endLabel);

        localVariables.clear();
        localVariables.putAll(previousVariables);
    }

    // Appels de fonctions et built-ins

    private String generateFunctionCall(MethodVisitor method, FunctionCallExpression call) throws CodeGenerationException {
        String descriptor = generateFunctionCallExpression(method, call);
        if (!descriptor.equals("V")) {
            method.visitInsn(POP);
        }
        return descriptor;
    }

    private String generateFunctionCallExpression(MethodVisitor method, FunctionCallExpression call) throws CodeGenerationException {
        String name = call.getFunctionName();
        if (isBuiltinFunction(name)) {
            return generateBuiltinCall(method, call);
        }
        if (name.equals("main")) {
            throw new CodeGenerationException("main cannot be called as a normal function");
        }

        FunctionDeclaration function = functions.get(name);
        if (function == null) {
            throw new CodeGenerationException("Unknown function: " + name);
        }

        for (int i = 0; i < call.getArguments().size(); i++) {
            String descriptor = generateExpression(method, call.getArguments().get(i));
            String expectedType = function.getParameters().get(i).getType();
            if (expectedType.equals("FLOAT") && descriptor.equals("I")) {
                method.visitInsn(I2F);
            }
        }

        method.visitMethodInsn(INVOKESTATIC, className, function.getName(), getFunctionDescriptor(function), false);
        return function.getReturnType() == null ? "V" : getJvmDescriptor(function.getReturnType());
    }

    private boolean isBuiltinFunction(String name) {
        return name.equals("read_INT")
                || name.equals("read_FLOAT")
                || name.equals("read_STRING")
                || name.equals("print_INT")
                || name.equals("print_FLOAT")
                || name.equals("print")
                || name.equals("println")
                || name.equals("str")
                || name.equals("length")
                || name.equals("floor")
                || name.equals("ceil");
    }

    private String generateBuiltinCall(MethodVisitor method, FunctionCallExpression call) throws CodeGenerationException {
        String name = call.getFunctionName();

        if (name.equals("read_INT")) {
            generateReadLine(method);
            method.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "trim", "()Ljava/lang/String;", false);
            method.visitMethodInsn(INVOKESTATIC, "java/lang/Integer", "parseInt", "(Ljava/lang/String;)I", false);
            return "I";
        }

        if (name.equals("read_FLOAT")) {
            generateReadLine(method);
            method.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "trim", "()Ljava/lang/String;", false);
            method.visitMethodInsn(INVOKESTATIC, "java/lang/Float", "parseFloat", "(Ljava/lang/String;)F", false);
            return "F";
        }

        if (name.equals("read_STRING")) {
            generateReadLine(method);
            return "Ljava/lang/String;";
        }

        if (name.equals("print") || name.equals("println") || name.equals("print_INT") || name.equals("print_FLOAT")) {
            generatePrintBuiltin(method, call);
            return "V";
        }

        if (name.equals("str")) {
            generateExpression(method, call.getArguments().get(0));
            method.visitInsn(I2C);
            method.visitMethodInsn(INVOKESTATIC, "java/lang/String", "valueOf", "(C)Ljava/lang/String;", false);
            return "Ljava/lang/String;";
        }

        if (name.equals("length")) {
            Expression argument = call.getArguments().get(0);
            String type = getExpressionLanguageType(argument);
            generateExpression(method, argument);

            if (type.equals("STRING")) {
                method.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "length", "()I", false);
                return "I";
            }
            if (type.endsWith("[]")) {
                method.visitInsn(ARRAYLENGTH);
                return "I";
            }
            throw new CodeGenerationException("length unsupported for type " + type);
        }

        if (name.equals("floor")) {
            generateExpression(method, call.getArguments().get(0));
            method.visitInsn(F2D);
            method.visitMethodInsn(INVOKESTATIC, "java/lang/Math", "floor", "(D)D", false);
            method.visitInsn(D2I);
            return "I";
        }

        if (name.equals("ceil")) {
            generateExpression(method, call.getArguments().get(0));
            method.visitInsn(F2D);
            method.visitMethodInsn(INVOKESTATIC, "java/lang/Math", "ceil", "(D)D", false);
            method.visitInsn(D2I);
            return "I";
        }

        throw new CodeGenerationException("Unknown built-in function: " + name);
    }

    private void generateReadLine(MethodVisitor method) {
        method.visitFieldInsn(GETSTATIC, className, "$reader", "Ljava/io/BufferedReader;");
        method.visitMethodInsn(INVOKEVIRTUAL, "java/io/BufferedReader", "readLine", "()Ljava/lang/String;", false);
    }

    private void generatePrintBuiltin(MethodVisitor method, FunctionCallExpression call) throws CodeGenerationException {
        String name = call.getFunctionName();
        if (name.equals("print") && call.getArguments().isEmpty()) {
            return;
        }

        method.visitFieldInsn(GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;");

        if (name.equals("println") && call.getArguments().isEmpty()) {
            method.visitMethodInsn(INVOKEVIRTUAL, "java/io/PrintStream", "println", "()V", false);
            return;
        }
        if (call.getArguments().isEmpty()) {
            throw new CodeGenerationException(name + " requires an argument");
        }

        String descriptor = generateExpression(method, call.getArguments().get(0));
        String javaMethod = name.equals("println") ? "println" : "print";
        method.visitMethodInsn(INVOKEVIRTUAL, "java/io/PrintStream", javaMethod, "(" + descriptor + ")V", false);
    }

    // Expressions

    private String generateExpression(MethodVisitor method, Expression expression) throws CodeGenerationException {
        if (expression instanceof IntegerLiteral) {
            method.visitLdcInsn(((IntegerLiteral) expression).getValue());
            return "I";
        }
        if (expression instanceof FloatLiteral) {
            method.visitLdcInsn(((FloatLiteral) expression).getValue());
            return "F";
        }
        if (expression instanceof StringLiteral) {
            method.visitLdcInsn(((StringLiteral) expression).getValue());
            return "Ljava/lang/String;";
        }
        if (expression instanceof BooleanLiteral) {
            method.visitInsn(((BooleanLiteral) expression).getValue() ? ICONST_1 : ICONST_0);
            return "Z";
        }
        if (expression instanceof IdentifierExpression) {
            return generateIdentifier(method, (IdentifierExpression) expression);
        }
        if (expression instanceof BinaryExpression) {
            return generateBinaryExpression(method, (BinaryExpression) expression);
        }
        if (expression instanceof UnaryExpression) {
            return generateUnaryExpression(method, (UnaryExpression) expression);
        }
        if (expression instanceof FunctionCallExpression) {
            return generateFunctionCallExpression(method, (FunctionCallExpression) expression);
        }
        if (expression instanceof ArrayCreationExpression) {
            return generateArrayCreation(method, (ArrayCreationExpression) expression);
        }
        if (expression instanceof ArrayAccessExpression) {
            return generateArrayAccess(method, (ArrayAccessExpression) expression);
        }
        if (expression instanceof CollectionConstructorExpression) {
            return generateCollectionConstructorExpression(method, (CollectionConstructorExpression) expression);
        }
        if (expression instanceof FieldAccessExpression) {
            return generateFieldAccess(method, (FieldAccessExpression) expression);
        }

        throw new CodeGenerationException("Expression not supported: " + expression.getClass().getSimpleName());
    }

    private String generateIdentifier(MethodVisitor method, IdentifierExpression identifier) throws CodeGenerationException {
        LocalVariable local = localVariables.get(identifier.getName());
        if (local != null) {
            method.visitVarInsn(getLoadInstruction(local.getType()), local.getSlot());
            return getJvmDescriptor(local.getType());
        }

        GlobalVariable global = globalVariables.get(identifier.getName());
        if (global != null) {
            method.visitFieldInsn(GETSTATIC, className, identifier.getName(), getJvmDescriptor(global.getType()));
            return getJvmDescriptor(global.getType());
        }

        throw new CodeGenerationException("Unknown variable: " + identifier.getName());
    }

    private String generateUnaryExpression(MethodVisitor method, UnaryExpression expression) throws CodeGenerationException {
        String operandType = getExpressionLanguageType(expression.getOperand());
        generateExpression(method, expression.getOperand());

        if (expression.getOperator().equals("-")) {
            if (operandType.equals("INT")) {
                method.visitInsn(INEG);
                return "I";
            }
            if (operandType.equals("FLOAT")) {
                method.visitInsn(FNEG);
                return "F";
            }
            throw new CodeGenerationException("Unary '-' unsupported for type " + operandType);
        }

        if (expression.getOperator().equals("not")) {
            method.visitInsn(ICONST_1);
            method.visitInsn(IXOR);
            return "Z";
        }

        throw new CodeGenerationException("Unsupported unary operator: " + expression.getOperator());
    }

    private String generateBinaryExpression(MethodVisitor method, BinaryExpression expression) throws CodeGenerationException {
        String operator = expression.getOperator();
        if (operator.equals("&&") || operator.equals("||")) {
            return generateLogicalExpression(method, expression);
        }

        String leftType = getExpressionLanguageType(expression.getLeft());
        String rightType = getExpressionLanguageType(expression.getRight());

        if (isComparisonOperator(operator)) {
            return generateComparison(method, expression, leftType, rightType);
        }

        if (operator.equals("+") && leftType.equals("STRING") && rightType.equals("STRING")) {
            generateExpression(method, expression.getLeft());
            generateExpression(method, expression.getRight());
            method.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "concat", "(Ljava/lang/String;)Ljava/lang/String;", false);
            return "Ljava/lang/String;";
        }

        boolean floatOperation = leftType.equals("FLOAT") || rightType.equals("FLOAT");
        generateExpression(method, expression.getLeft());
        if (floatOperation && leftType.equals("INT")) {
            method.visitInsn(I2F);
        }

        generateExpression(method, expression.getRight());
        if (floatOperation && rightType.equals("INT")) {
            method.visitInsn(I2F);
        }

        if (floatOperation) {
            switch (operator) {
                case "+": method.visitInsn(FADD); break;
                case "-": method.visitInsn(FSUB); break;
                case "*": method.visitInsn(FMUL); break;
                case "/": method.visitInsn(FDIV); break;
                default: throw new CodeGenerationException("Unsupported FLOAT operator: " + operator);
            }
            return "F";
        }

        switch (operator) {
            case "+": method.visitInsn(IADD); break;
            case "-": method.visitInsn(ISUB); break;
            case "*": method.visitInsn(IMUL); break;
            case "/": method.visitInsn(IDIV); break;
            case "%": method.visitInsn(IREM); break;
            default: throw new CodeGenerationException("Unsupported INT operator: " + operator);
        }
        return "I";
    }

    private boolean isComparisonOperator(String operator) {
        return operator.equals("==") || operator.equals("=/=") || operator.equals("<") || operator.equals(">")
                || operator.equals("<=") || operator.equals(">=");
    }

    private String generateLogicalExpression(MethodVisitor method, BinaryExpression expression) throws CodeGenerationException {
        String operator = expression.getOperator();
        Label trueLabel = new Label();
        Label falseLabel = new Label();
        Label endLabel = new Label();

        if (operator.equals("&&")) {
            generateExpression(method, expression.getLeft());
            method.visitJumpInsn(IFEQ, falseLabel);
            generateExpression(method, expression.getRight());
            method.visitJumpInsn(IFEQ, falseLabel);
            method.visitInsn(ICONST_1);
            method.visitJumpInsn(GOTO, endLabel);
            method.visitLabel(falseLabel);
            method.visitInsn(ICONST_0);
            method.visitLabel(endLabel);
            return "Z";
        }

        if (operator.equals("||")) {
            generateExpression(method, expression.getLeft());
            method.visitJumpInsn(IFNE, trueLabel);
            generateExpression(method, expression.getRight());
            method.visitJumpInsn(IFNE, trueLabel);
            method.visitInsn(ICONST_0);
            method.visitJumpInsn(GOTO, endLabel);
            method.visitLabel(trueLabel);
            method.visitInsn(ICONST_1);
            method.visitLabel(endLabel);
            return "Z";
        }

        throw new CodeGenerationException("Unsupported logical operator: " + operator);
    }

    private String generateComparison(MethodVisitor method, BinaryExpression expression, String leftType, String rightType) throws CodeGenerationException {
        String operator = expression.getOperator();
        Label trueLabel = new Label();
        Label endLabel = new Label();

        if (leftType.equals("FLOAT") || rightType.equals("FLOAT")) {
            generateExpression(method, expression.getLeft());
            if (leftType.equals("INT")) {
                method.visitInsn(I2F);
            }

            generateExpression(method, expression.getRight());
            if (rightType.equals("INT")) {
                method.visitInsn(I2F);
            }

            method.visitInsn(operator.equals("<") || operator.equals("<=") ? FCMPG : FCMPL);
            switch (operator) {
                case "<": method.visitJumpInsn(IFLT, trueLabel); break;
                case "<=": method.visitJumpInsn(IFLE, trueLabel); break;
                case ">": method.visitJumpInsn(IFGT, trueLabel); break;
                case ">=": method.visitJumpInsn(IFGE, trueLabel); break;
                case "==": method.visitJumpInsn(IFEQ, trueLabel); break;
                case "=/=": method.visitJumpInsn(IFNE, trueLabel); break;
                default: throw new CodeGenerationException("Unsupported comparison: " + operator);
            }

            generateBooleanResult(method, trueLabel, endLabel);
            return "Z";
        }

        if (leftType.equals("STRING") && rightType.equals("STRING")) {
            generateExpression(method, expression.getLeft());
            generateExpression(method, expression.getRight());
            method.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "equals", "(Ljava/lang/Object;)Z", false);

            if (operator.equals("==")) {
                return "Z";
            }
            if (operator.equals("=/=")) {
                method.visitInsn(ICONST_1);
                method.visitInsn(IXOR);
                return "Z";
            }
            throw new CodeGenerationException("Unsupported STRING comparison: " + operator);
        }

        generateExpression(method, expression.getLeft());
        generateExpression(method, expression.getRight());

        int jumpInstruction;
        switch (operator) {
            case "==": jumpInstruction = IF_ICMPEQ; break;
            case "=/=": jumpInstruction = IF_ICMPNE; break;
            case "<": jumpInstruction = IF_ICMPLT; break;
            case ">": jumpInstruction = IF_ICMPGT; break;
            case "<=": jumpInstruction = IF_ICMPLE; break;
            case ">=": jumpInstruction = IF_ICMPGE; break;
            default: throw new CodeGenerationException("Unsupported comparison: " + operator);
        }

        method.visitJumpInsn(jumpInstruction, trueLabel);
        generateBooleanResult(method, trueLabel, endLabel);
        return "Z";
    }

    private void generateBooleanResult(MethodVisitor method, Label trueLabel, Label endLabel) {
        method.visitInsn(ICONST_0);
        method.visitJumpInsn(GOTO, endLabel);
        method.visitLabel(trueLabel);
        method.visitInsn(ICONST_1);
        method.visitLabel(endLabel);
    }

    // Tableaux

    private String generateArrayCreation(MethodVisitor method, ArrayCreationExpression expression) throws CodeGenerationException {
        String elementType = expression.getElementType();
        String sizeDescriptor = generateExpression(method, expression.getSize());
        if (!sizeDescriptor.equals("I")) {
            throw new CodeGenerationException("ARRAY size must be INT");
        }

        if (elementType.equals("INT")) {
            method.visitIntInsn(NEWARRAY, T_INT);
            return "[I";
        }
        if (elementType.equals("FLOAT")) {
            method.visitIntInsn(NEWARRAY, T_FLOAT);
            return "[F";
        }
        if (elementType.equals("BOOL")) {
            method.visitIntInsn(NEWARRAY, T_BOOLEAN);
            return "[Z";
        }
        if (elementType.equals("STRING")) {
            method.visitTypeInsn(ANEWARRAY, "java/lang/String");
            return "[Ljava/lang/String;";
        }

        method.visitTypeInsn(ANEWARRAY, elementType);
        return "[L" + elementType + ";";
    }

    private String generateArrayAccess(MethodVisitor method, ArrayAccessExpression expression) throws CodeGenerationException {
        String targetType = getExpressionLanguageType(expression.getArray());

        if (targetType.equals("STRING")) {
            generateExpression(method, expression.getArray());
            generateExpression(method, expression.getIndex());
            method.visitMethodInsn(INVOKEVIRTUAL, "java/lang/String", "charAt", "(I)C", false);
            return "I";
        }

        if (!targetType.endsWith("[]")) {
            throw new CodeGenerationException("Cannot index type " + targetType);
        }

        generateExpression(method, expression.getArray());
        String indexDescriptor = generateExpression(method, expression.getIndex());
        if (!indexDescriptor.equals("I")) {
            throw new CodeGenerationException("ARRAY index must be INT");
        }

        String elementType = targetType.substring(0, targetType.length() - 2);
        if (elementType.equals("INT")) {
            method.visitInsn(IALOAD);
            return "I";
        }
        if (elementType.equals("BOOL")) {
            method.visitInsn(BALOAD);
            return "Z";
        }
        if (elementType.equals("FLOAT")) {
            method.visitInsn(FALOAD);
            return "F";
        }

        method.visitInsn(AALOAD);
        return getJvmDescriptor(elementType);
    }

    // Collections

    private String generateCollectionConstructorExpression(MethodVisitor method, CollectionConstructorExpression expression) throws CodeGenerationException {
        String collectionName = expression.getCollectionName();
        CollectionDeclaration collection = collections.get(collectionName);
        if (collection == null) {
            throw new CodeGenerationException("Unknown collection: " + collectionName);
        }

        method.visitTypeInsn(NEW, collectionName);
        method.visitInsn(DUP);

        for (int i = 0; i < expression.getArguments().size(); i++) {
            String descriptor = generateExpression(method, expression.getArguments().get(i));
            String expectedType = collection.getFields().get(i).getType();
            if (expectedType.equals("FLOAT") && descriptor.equals("I")) {
                method.visitInsn(I2F);
            }
        }

        method.visitMethodInsn(INVOKESPECIAL, collectionName, "<init>", getCollectionConstructorDescriptor(collection), false);
        return "L" + collectionName + ";";
    }

    private String generateFieldAccess(MethodVisitor method, FieldAccessExpression expression) throws CodeGenerationException {
        String objectType = getExpressionLanguageType(expression.getObject());
        String fieldType = getCollectionFieldType(objectType, expression.getFieldName());
        generateExpression(method, expression.getObject());
        method.visitFieldInsn(GETFIELD, objectType, expression.getFieldName(), getJvmDescriptor(fieldType));
        return getJvmDescriptor(fieldType);
    }

    private String getCollectionFieldType(String collectionType, String fieldName) throws CodeGenerationException {
        CollectionDeclaration collection = collections.get(collectionType);
        if (collection == null) {
            throw new CodeGenerationException("Type '" + collectionType + "' is not a collection");
        }

        for (VariableDeclaration field : collection.getFields()) {
            if (field.getName().equals(fieldName)) {
                return field.getType();
            }
        }

        throw new CodeGenerationException("Collection '" + collectionType + "' has no field '" + fieldName + "'");
    }

    private String getCollectionConstructorDescriptor(CollectionDeclaration collection) throws CodeGenerationException {
        StringBuilder descriptor = new StringBuilder("(");
        for (VariableDeclaration field : collection.getFields()) {
            descriptor.append(getJvmDescriptor(field.getType()));
        }
        descriptor.append(")V");
        return descriptor.toString();
    }

    private void generateCollectionClasses(Path mainOutputPath) throws CodeGenerationException, IOException {
        Path outputDirectory = mainOutputPath.getParent();
        if (outputDirectory == null) {
            outputDirectory = Path.of(".");
        }

        for (CollectionDeclaration collection : collections.values()) {
            if (collection.getName().equals(className)) {
                throw new CodeGenerationException("Collection name '" + collection.getName() + "' conflicts with output class name");
            }

            Path collectionPath = outputDirectory.resolve(collection.getName() + ".class");
            Files.write(collectionPath, generateCollectionClass(collection));
        }
    }

    private byte[] generateCollectionClass(CollectionDeclaration collection) throws CodeGenerationException {
        String collectionName = collection.getName();
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        writer.visit(V1_8, ACC_PUBLIC | ACC_SUPER, collectionName, null, "java/lang/Object", null);

        for (VariableDeclaration field : collection.getFields()) {
            writer.visitField(ACC_PUBLIC, field.getName(), getJvmDescriptor(field.getType()), null, null).visitEnd();
        }

        generateCollectionConstructor(writer, collection);
        writer.visitEnd();
        return writer.toByteArray();
    }

    private void generateCollectionConstructor(ClassWriter writer, CollectionDeclaration collection) throws CodeGenerationException {
        String collectionName = collection.getName();
        MethodVisitor method = writer.visitMethod(ACC_PUBLIC, "<init>", getCollectionConstructorDescriptor(collection), null, null);
        method.visitCode();
        method.visitVarInsn(ALOAD, 0);
        method.visitMethodInsn(INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);

        int slot = 1;
        for (VariableDeclaration field : collection.getFields()) {
            method.visitVarInsn(ALOAD, 0);
            method.visitVarInsn(getLoadInstruction(field.getType()), slot);
            method.visitFieldInsn(PUTFIELD, collectionName, field.getName(), getJvmDescriptor(field.getType()));
            slot++;
        }

        method.visitInsn(RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
    }

    // Types JVM

    private String getExpressionLanguageType(Expression expression) throws CodeGenerationException {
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
            IdentifierExpression identifier = (IdentifierExpression) expression;
            LocalVariable local = localVariables.get(identifier.getName());
            if (local != null) {
                return local.getType();
            }
            GlobalVariable global = globalVariables.get(identifier.getName());
            if (global != null) {
                return global.getType();
            }
            throw new CodeGenerationException("Unknown variable: " + identifier.getName());
        }
        if (expression instanceof UnaryExpression) {
            UnaryExpression unary = (UnaryExpression) expression;
            if (unary.getOperator().equals("not")) {
                return "BOOL";
            }
            if (unary.getOperator().equals("-")) {
                return getExpressionLanguageType(unary.getOperand());
            }
        }
        if (expression instanceof BinaryExpression) {
            BinaryExpression binary = (BinaryExpression) expression;
            String operator = binary.getOperator();
            if (isComparisonOperator(operator) || operator.equals("&&") || operator.equals("||")) {
                return "BOOL";
            }

            String left = getExpressionLanguageType(binary.getLeft());
            String right = getExpressionLanguageType(binary.getRight());
            if (operator.equals("+") && left.equals("STRING") && right.equals("STRING")) {
                return "STRING";
            }
            return left.equals("FLOAT") || right.equals("FLOAT") ? "FLOAT" : "INT";
        }
        if (expression instanceof FunctionCallExpression) {
            FunctionCallExpression call = (FunctionCallExpression) expression;
            String name = call.getFunctionName();

            switch (name) {
                case "read_INT":
                case "length":
                case "floor":
                case "ceil":
                    return "INT";
                case "read_FLOAT":
                    return "FLOAT";
                case "read_STRING":
                case "str":
                    return "STRING";
                case "print":
                case "println":
                case "print_INT":
                case "print_FLOAT":
                    throw new CodeGenerationException("Function '" + name + "' does not return a value");
                default:
                    FunctionDeclaration function = functions.get(name);
                    if (function == null) {
                        throw new CodeGenerationException("Unknown function: " + name);
                    }
                    if (function.getReturnType() == null) {
                        throw new CodeGenerationException("Function '" + name + "' does not return a value");
                    }
                    return function.getReturnType();
            }
        }
        if (expression instanceof ArrayCreationExpression) {
            return ((ArrayCreationExpression) expression).getElementType() + "[]";
        }
        if (expression instanceof ArrayAccessExpression) {
            String targetType = getExpressionLanguageType(((ArrayAccessExpression) expression).getArray());
            if (targetType.equals("STRING")) {
                return "INT";
            }
            if (!targetType.endsWith("[]")) {
                throw new CodeGenerationException("Cannot index type " + targetType);
            }
            return targetType.substring(0, targetType.length() - 2);
        }
        if (expression instanceof CollectionConstructorExpression) {
            return ((CollectionConstructorExpression) expression).getCollectionName();
        }
        if (expression instanceof FieldAccessExpression) {
            FieldAccessExpression access = (FieldAccessExpression) expression;
            String objectType = getExpressionLanguageType(access.getObject());
            return getCollectionFieldType(objectType, access.getFieldName());
        }

        throw new CodeGenerationException("Cannot determine expression type for " + expression.getClass().getSimpleName());
    }

    private String getJvmDescriptor(String type) throws CodeGenerationException {
        switch (type) {
            case "INT": return "I";
            case "FLOAT": return "F";
            case "BOOL": return "Z";
            case "STRING": return "Ljava/lang/String;";
            case "INT[]": return "[I";
            case "FLOAT[]": return "[F";
            case "BOOL[]": return "[Z";
            case "STRING[]": return "[Ljava/lang/String;";
            default:
                if (type.endsWith("[]")) {
                    return "[L" + type.substring(0, type.length() - 2) + ";";
                }
                if (!type.isEmpty() && Character.isUpperCase(type.charAt(0))) {
                    return "L" + type + ";";
                }
                throw new CodeGenerationException("Unsupported type: " + type);
        }
    }

    private int getStoreInstruction(String type) throws CodeGenerationException {
        if (type.equals("INT") || type.equals("BOOL")) {
            return ISTORE;
        }
        if (type.equals("FLOAT")) {
            return FSTORE;
        }
        if (isReferenceType(type)) {
            return ASTORE;
        }
        throw new CodeGenerationException("Unsupported variable type: " + type);
    }

    private int getLoadInstruction(String type) throws CodeGenerationException {
        if (type.equals("INT") || type.equals("BOOL")) {
            return ILOAD;
        }
        if (type.equals("FLOAT")) {
            return FLOAD;
        }
        if (isReferenceType(type)) {
            return ALOAD;
        }
        throw new CodeGenerationException("Unsupported variable type: " + type);
    }

    private int getReturnInstruction(String type) throws CodeGenerationException {
        if (type.equals("INT") || type.equals("BOOL")) {
            return IRETURN;
        }
        if (type.equals("FLOAT")) {
            return FRETURN;
        }
        if (isReferenceType(type)) {
            return ARETURN;
        }
        throw new CodeGenerationException("Unsupported return type: " + type);
    }

    private boolean isReferenceType(String type) {
        return type.equals("STRING") || type.endsWith("[]") || (!type.isEmpty() && Character.isUpperCase(type.charAt(0)));
    }
}
