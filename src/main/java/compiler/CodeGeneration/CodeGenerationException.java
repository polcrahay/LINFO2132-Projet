package compiler.CodeGeneration;

public class CodeGenerationException extends Exception {

    public CodeGenerationException(String message) {
        super("CodeGenerationError: " + message);
    }
}
