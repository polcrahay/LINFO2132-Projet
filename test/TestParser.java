import compiler.Lexer.Lexer;
import compiler.Lexer.LexerException;
import compiler.Parser.Parser;
import compiler.Parser.ParserException;
import compiler.Parser.AST.Program;
import compiler.Parser.AST.declarations.*;
import compiler.Parser.AST.expressions.*;
import compiler.Parser.AST.statements.*;

import org.junit.Test;

import java.io.FileReader;
import java.io.Reader;
import java.io.StringReader;

import static org.junit.Assert.*;

public class TestParser {

    private Program parse(String source) throws LexerException, ParserException {
        Lexer lexer = new Lexer(new StringReader(source));
        return new Parser(lexer).getAST();
    }

    @Test
    public void testVariableDeclaration() throws Exception {
        Program program = parse("INT x = 42;");

        assertEquals(1, program.getElements().size());
        assertTrue(program.getElements().get(0) instanceof VariableDeclaration);

        VariableDeclaration declaration = (VariableDeclaration) program.getElements().get(0);
        assertEquals("INT", declaration.getType());
        assertEquals("x", declaration.getName());
        assertTrue(declaration.getInitializer() instanceof IntegerLiteral);
        assertEquals(42, ((IntegerLiteral) declaration.getInitializer()).getValue());
    }

    @Test
    public void testOperatorPrecedence() throws Exception {
        Program program = parse("INT x = 1 + 2 * 3;");
        VariableDeclaration declaration = (VariableDeclaration) program.getElements().get(0);
        BinaryExpression addition = (BinaryExpression) declaration.getInitializer();

        assertEquals("+", addition.getOperator());
        assertTrue(addition.getLeft() instanceof IntegerLiteral);
        assertTrue(addition.getRight() instanceof BinaryExpression);
        assertEquals("*", ((BinaryExpression) addition.getRight()).getOperator());
    }

    @Test
    public void testLeftAssociativity() throws Exception {
        Program program = parse("INT x = 10 - 5 - 2;");
        VariableDeclaration declaration = (VariableDeclaration) program.getElements().get(0);
        BinaryExpression root = (BinaryExpression) declaration.getInitializer();

        assertEquals("-", root.getOperator());
        assertTrue(root.getLeft() instanceof BinaryExpression);
        assertEquals("-", ((BinaryExpression) root.getLeft()).getOperator());
    }

    @Test
    public void testCollectionAndArray() throws Exception {
        Program program = parse(
                "coll Point { INT x; INT y; }"
                        + "Point p = Point(1, 2);"
                        + "INT[] values = INT ARRAY [5];"
        );

        assertEquals(3, program.getElements().size());
        assertTrue(program.getElements().get(0) instanceof CollectionDeclaration);

        VariableDeclaration point = (VariableDeclaration) program.getElements().get(1);
        assertTrue(point.getInitializer() instanceof CollectionConstructorExpression);

        VariableDeclaration array = (VariableDeclaration) program.getElements().get(2);
        assertEquals("INT[]", array.getType());
        assertTrue(array.getInitializer() instanceof ArrayCreationExpression);
    }

    @Test
    public void testFunctionDeclaration() throws Exception {
        Program program = parse("def INT square(INT x) { return x * x; }");
        FunctionDeclaration function = (FunctionDeclaration) program.getElements().get(0);

        assertEquals("square", function.getName());
        assertEquals("INT", function.getReturnType());
        assertEquals(1, function.getParameters().size());
        assertEquals("INT", function.getParameters().get(0).getType());
        assertEquals("x", function.getParameters().get(0).getName());
        assertEquals(1, function.getBody().getStatements().size());
        assertTrue(function.getBody().getStatements().get(0) instanceof ReturnStatement);
    }

    @Test
    public void testVoidFunction() throws Exception {
        Program program = parse("def main() { println(\"hello\"); }");
        FunctionDeclaration main = (FunctionDeclaration) program.getElements().get(0);

        assertNull(main.getReturnType());
    }

    @Test
    public void testControlStructures() throws Exception {
        Program program = parse(
                "def main() {"
                        + " INT x = 0;"
                        + " while (x < 10) {"
                        + "   if (x == 5) { println(x); }"
                        + "   else { x = x + 1; }"
                        + " }"
                        + "}"
        );

        FunctionDeclaration main = (FunctionDeclaration) program.getElements().get(0);
        assertEquals(2, main.getBody().getStatements().size());
        assertTrue(main.getBody().getStatements().get(1) instanceof WhileStatement);

        WhileStatement whileStatement = (WhileStatement) main.getBody().getStatements().get(1);
        assertTrue(whileStatement.getCondition() instanceof BinaryExpression);
        assertEquals(1, whileStatement.getBody().getStatements().size());
        assertTrue(whileStatement.getBody().getStatements().get(0) instanceof IfStatement);
    }

    @Test
    public void testForLoopWithDeclaration() throws Exception {
        Program program = parse(
                "def main() { for (INT i; 1 -> 10; i + 1) { println(i); } }"
        );

        FunctionDeclaration main = (FunctionDeclaration) program.getElements().get(0);
        ForStatement loop = (ForStatement) main.getBody().getStatements().get(0);

        assertEquals("INT", loop.getVariableType());
        assertEquals("i", loop.getVariableName());
    }

    @Test
    public void testForLoopWithExistingVariable() throws Exception {
        Program program = parse(
                "def main() { INT i = 0; for (i; 1 -> 10; i + 1) { } }"
        );

        FunctionDeclaration main = (FunctionDeclaration) program.getElements().get(0);
        ForStatement loop = (ForStatement) main.getBody().getStatements().get(1);

        assertNull(loop.getVariableType());
        assertEquals("i", loop.getVariableName());
    }

    @Test
    public void testSemanticErrorIsAcceptedByParser() throws Exception {
        Program program = parse("INT x = \"hello\";");

        assertNotNull(program);
        VariableDeclaration declaration = (VariableDeclaration) program.getElements().get(0);
        assertTrue(declaration.getInitializer() instanceof StringLiteral);
    }

    @Test
    public void testMissingSemicolonThrowsParserException() {
        assertThrows(ParserException.class, () -> parse("INT x = 3"));
    }

    @Test
    public void testMissingExpressionThrowsParserException() {
        assertThrows(ParserException.class, () -> parse("INT x = ;"));
    }

    @Test
    public void testMissingClosingBraceThrowsParserException() {
        assertThrows(ParserException.class, () -> parse("def main() { INT x = 3;"));
    }

    @Test
    public void testInvalidAssignmentTargetThrowsParserException() {
        assertThrows(ParserException.class,
                () -> parse("def main() { foo()[2] = 3; }"));
    }

    @Test
    public void testWholeProvidedExample() throws Exception {
        try (Reader reader = new FileReader("code_example.txt")) {
            Program program = new Parser(new Lexer(reader)).getAST();

            assertNotNull(program);
            assertFalse(program.getElements().isEmpty());
        }
    }
}