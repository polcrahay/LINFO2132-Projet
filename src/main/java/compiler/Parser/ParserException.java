package compiler.Parser;

public class ParserException extends Exception {

    public ParserException(
            String message,
            int line,
            int column
    ) {
        super(message + " at line " + line + ", column " + column
        );
    }
}