package compiler;

import compiler.CodeGeneration.CodeGenerationException;
import compiler.CodeGeneration.CodeGenerator;
import compiler.Lexer.Lexer;
import compiler.Lexer.LexerException;
import compiler.Lexer.Symbol;
import compiler.Lexer.SymbolType;
import compiler.Parser.AST.Program;
import compiler.Parser.Parser;
import compiler.Parser.ParserException;
import compiler.Semantic.SemanticAnalyzer;
import compiler.Semantic.SemanticException;

import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;

public class Compiler {

    public static void main(String[] args) {

        if (args.length == 3 && args[1].equals("-o")) {
            compile(args[0], args[2]);
            return;
        }
        if (args.length == 1) {
            args = new String[]{"-semantic", args[0]};
        }

        if (args.length < 2) {
            printUsage();
            System.exit(1);
        }

        String mode = args[0];
        String file = args[1];

        try (Reader reader = new FileReader(file)) {
            Lexer lexer = new Lexer(reader);

            if (mode.equals("-lexer")) {
                runLexer(lexer);
                return;
            }

            if (mode.equals("-parser")) {
                Parser parser = new Parser(lexer);
                parser.getAST().print("");
                return;
            }

            if (mode.equals("-semantic")) {
                Parser parser = new Parser(lexer);
                SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer(parser.getAST());
                semanticAnalyzer.analyze();
                System.out.println("Semantic analysis successful");
                return;
            }

            System.err.println("Unknown mode: " + mode);
            printUsage();
            System.exit(1);

        } catch (IOException e) {
            System.err.println("Could not read '" + file + "': " + e.getMessage());
            System.exit(2);
        } catch (LexerException e) {
            System.err.println("Lexer error: " + e.getMessage());
            System.exit(3);
        } catch (ParserException e) {
            System.err.println("Parser error: " + e.getMessage());
            System.exit(4);
        } catch (SemanticException e) {
            System.err.println(e.getMessage());
            System.exit(5);
        }
    }

    // Compilation

    private static void compile(String sourceFile, String targetFile) {
        try (Reader reader = new FileReader(sourceFile)) {
            Lexer lexer = new Lexer(reader);
            Parser parser = new Parser(lexer);
            Program ast = parser.getAST();

            SemanticAnalyzer semanticAnalyzer = new SemanticAnalyzer(ast);
            semanticAnalyzer.analyze();

            CodeGenerator generator = new CodeGenerator(ast);
            generator.generate(targetFile);

            System.out.println("Generated " + targetFile);

        } catch (IOException e) {
            System.err.println("Could not read/write file: " + e.getMessage());
            System.exit(2);
        } catch (LexerException e) {
            System.err.println("Lexer error: " + e.getMessage());
            System.exit(3);
        } catch (ParserException e) {
            System.err.println("Parser error: " + e.getMessage());
            System.exit(4);
        } catch (SemanticException e) {
            System.err.println(e.getMessage());
            System.exit(5);
        } catch (CodeGenerationException e) {
            System.err.println(e.getMessage());
            System.exit(6);
        }
    }

    // Modes

    private static void runLexer(Lexer lexer) throws LexerException {
        Symbol symbol;
        do {
            symbol = lexer.getNextSymbol();
            System.out.println(symbol);
        } while (symbol.getType() != SymbolType.END);
    }

    private static void printUsage() {
        System.err.println(
                "Usage:\n"
                        + "  -lexer <filepath>\n"
                        + "  -parser <filepath>\n"
                        + "  -semantic <filepath>\n"
                        + "  <source> -o <target.class>"
        );
    }
}