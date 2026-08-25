import compiler.Lexer.Lexer;
import compiler.Parser.Parser;
import compiler.Parser.AST.Program;
import compiler.Semantic.SemanticAnalyzer;
import compiler.Semantic.SemanticException;

import org.junit.Test;

import java.io.StringReader;

import static org.junit.Assert.*;

public class TestSemantic {

    private void analyze(String source) throws Exception {
        Program program = new Parser(new Lexer(new StringReader(source))).getAST();
        new SemanticAnalyzer(program).analyze();
    }

    private void expectSemanticError(String source, String expectedError) throws Exception {
        try {
            analyze(source);
            fail("Expected " + expectedError + " but semantic analysis succeeded");
        } catch (SemanticException e) {
            assertTrue(
                    "Expected error containing " + expectedError + ", got: " + e.getMessage(),
                    e.getMessage().contains(expectedError)
            );
        }
    }

    @Test
    public void testValidProgram() throws Exception {
        analyze(
                "INT x = 3;"
                        + "def INT square(INT value) { return value * value; }"
                        + "def main() { INT y = square(x); }"
        );
    }

    @Test
    public void testTypeError() throws Exception {
        expectSemanticError("INT x = \"hello\";", "TypeError");
    }

    @Test
    public void testOperatorError() throws Exception {
        expectSemanticError("INT x = 1 + true;", "OperatorError");
    }

    @Test
    public void testArgumentError() throws Exception {
        expectSemanticError(
                "def INT square(INT x) { return x * x; }"
                        + "def main() { BOOL b = true; INT x = square(b); }",
                "ArgumentError"
        );
    }

    @Test
    public void testMissingConditionError() throws Exception {
        expectSemanticError("def main() { if (3) { } }", "MissingConditionError");
    }

    @Test
    public void testReturnError() throws Exception {
        expectSemanticError("def INT foo() { return true; }", "ReturnError");
    }

    @Test
    public void testScopeError() throws Exception {
        expectSemanticError("def main() { INT x = y; }", "ScopeError");
    }

    @Test
    public void testCollectionError() throws Exception {
        expectSemanticError(
                "coll Point { INT x; } coll Point { INT y; }",
                "CollectionError"
        );
    }
}