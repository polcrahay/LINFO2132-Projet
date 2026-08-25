import compiler.CodeGeneration.CodeGenerator;
import compiler.Lexer.Lexer;
import compiler.Parser.Parser;
import compiler.Parser.AST.Program;
import compiler.Semantic.SemanticAnalyzer;

import org.junit.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.Assert.*;

public class TestCodeGeneration {

    private void compile(String source, Path target) throws Exception {
        Program program = new Parser(new Lexer(new StringReader(source))).getAST();
        new SemanticAnalyzer(program).analyze();
        new CodeGenerator(program).generate(target.toString());
    }

    private String run(Path directory, String className, String input) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(
                getJavaCommand(),
                "-cp",
                directory.toString(),
                className
        );
        builder.redirectErrorStream(true);

        Process process = builder.start();

        if (input != null) {
            try (OutputStream output = process.getOutputStream()) {
                output.write(input.getBytes(StandardCharsets.UTF_8));
            }
        } else {
            process.getOutputStream().close();
        }

        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int exitCode = process.waitFor();

        assertEquals("Generated program failed:\n" + output, 0, exitCode);
        return output.replace("\r\n", "\n");
    }

    private String compileAndRun(String source) throws Exception {
        return compileAndRun(source, null);
    }

    private String compileAndRun(String source, String input) throws Exception {
        Path directory = Files.createTempDirectory("codegen-test-");

        try {
            compile(source, directory.resolve("Test.class"));
            return run(directory, "Test", input);
        } finally {
            deleteDirectory(directory);
        }
    }

    private String getJavaCommand() {
        String executable = System.getProperty("os.name").toLowerCase().contains("win")
                ? "java.exe"
                : "java";

        return Path.of(System.getProperty("java.home"), "bin", executable).toString();
    }

    private void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }

        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).collect(Collectors.toList())) {
                Files.deleteIfExists(path);
            }
        }
    }

    @Test
    public void testHelloWorld() throws Exception {
        String output = compileAndRun(
                "def main() { println(\"hello\"); }"
        );

        assertEquals("hello\n", output);
    }

    @Test
    public void testFunctionsAndControlFlow() throws Exception {
        String output = compileAndRun(
                "def INT square(INT x) { return x * x; }"
                        + "def main() {"
                        + " INT x = 1;"
                        + " while (x < 4) {"
                        + "   println(square(x));"
                        + "   x = x + 1;"
                        + " }"
                        + " if (x == 4) { println(\"done\"); }"
                        + "}"
        );

        assertEquals("1\n4\n9\ndone\n", output);
    }

    @Test
    public void testGlobalsAndForLoop() throws Exception {
        String output = compileAndRun(
                "final INT base = 2;"
                        + "INT total = 0;"
                        + "def main() {"
                        + " for (INT i; 0 -> 4; i + 1) {"
                        + "   total = total + base;"
                        + " }"
                        + " println(total);"
                        + "}"
        );

        assertEquals("8\n", output);
    }

    @Test
    public void testArrays() throws Exception {
        String output = compileAndRun(
                "def main() {"
                        + " INT[] values = INT ARRAY [3];"
                        + " values[0] = 4;"
                        + " values[1] = 5;"
                        + " println(values[0] + values[1]);"
                        + " println(length(values));"
                        + "}"
        );

        assertEquals("9\n3\n", output);
    }

    @Test
    public void testCollections() throws Exception {
        Path directory = Files.createTempDirectory("codegen-collection-test-");

        try {
            String source =
                    "coll Point { INT x; INT y; }"
                            + "def main() {"
                            + " Point p = Point(3, 7);"
                            + " println(p.x + p.y);"
                            + " p.x = 10;"
                            + " println(p.x);"
                            + "}";

            compile(source, directory.resolve("Test.class"));

            assertTrue(Files.exists(directory.resolve("Test.class")));
            assertTrue(Files.exists(directory.resolve("Point.class")));

            assertEquals("10\n10\n", run(directory, "Test", null));
        } finally {
            deleteDirectory(directory);
        }
    }

    @Test
    public void testBuiltins() throws Exception {
        String output = compileAndRun(
                "def main() {"
                        + " println(str(65));"
                        + " println(length(\"hello\"));"
                        + " println(floor(3.8));"
                        + " println(ceil(3.2));"
                        + "}"
        );

        assertEquals("A\n5\n3\n4\n", output);
    }

    @Test
    public void testReadBuiltins() throws Exception {
        String output = compileAndRun(
                "def main() {"
                        + " INT i = read_INT();"
                        + " FLOAT f = read_FLOAT();"
                        + " STRING s = read_STRING();"
                        + " println(i);"
                        + " println(f);"
                        + " println(s);"
                        + "}",
                "42\n3.5\nhello world\n"
        );

        assertEquals("42\n3.5\nhello world\n", output);
    }

    @Test
    public void testSeparateLocalVariablesBetweenFunctions() throws Exception {
        String output = compileAndRun(
                "def showValue() {"
                        + " INT value = 20;"
                        + " println(value);"
                        + "}"
                        + "def main() {"
                        + " INT value = 10;"
                        + " println(value);"
                        + " showValue();"
                        + " println(value);"
                        + "}"
        );

        assertEquals("10\n20\n10\n", output);
    }
}
