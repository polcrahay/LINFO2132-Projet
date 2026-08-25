package compiler.Semantic;

public class SemanticException extends Exception {

    private final String errorType;
    private final int line;
    private final int column;

    public SemanticException(
            String errorType,
            String message,
            int line,
            int column
    ) {
        super(
                errorType
                        + ": "
                        + message
                        + " at line "
                        + line
                        + ", column "
                        + column
        );

        this.errorType = errorType;
        this.line = line;
        this.column = column;
    }

    public String getErrorType() {
        return errorType;
    }

    public int getLine() {
        return line;
    }

    public int getColumn() {
        return column;
    }
}