package compiler.Lexer;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

public class Lexer {

    private final Reader input;
    private final ArrayDeque<Integer> lookahead = new ArrayDeque<>();

    private int line = 1;
    private int column = 0;

    private static final Map<String, SymbolType> RESERVED = new HashMap<>();

    static {
        for (String keyword : new String[]{"final", "coll", "def", "for", "while", "if", "else", "return", "not", "ARRAY"}) {
            RESERVED.put(keyword, SymbolType.KEYWORD);
        }

        for (String type : new String[]{"INT", "FLOAT", "STRING", "BOOL"}) {
            RESERVED.put(type, SymbolType.TYPE);
        }

        RESERVED.put("true", SymbolType.BOOL);
        RESERVED.put("false", SymbolType.BOOL);
    }

    public Lexer(Reader input) {
        this.input = input;
    }

    // Input

    private int peek(int distance) throws IOException {
        while (lookahead.size() <= distance) {
            lookahead.addLast(input.read());
        }

        int index = 0;
        for (int value : lookahead) {
            if (index == distance) {
                return value;
            }
            index++;
        }
        return -1;
    }

    private int advance() throws IOException {
        int c = lookahead.isEmpty() ? input.read() : lookahead.removeFirst();

        if (c == '\n') {
            line++;
            column = 0;
        } else if (c != -1) {
            column++;
        }

        return c;
    }

    private void skipWhitespaceAndComments() throws IOException {
        while (true) {
            int c = peek(0);

            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                advance();
            } else if (c == '#') {
                while (peek(0) != -1 && peek(0) != '\n') {
                    advance();
                }
            } else {
                return;
            }
        }
    }

    // Character helpers

    private boolean isAsciiLowercase(int c) {
        return c >= 'a' && c <= 'z';
    }

    private boolean isAsciiUppercase(int c) {
        return c >= 'A' && c <= 'Z';
    }

    private boolean isAsciiLetter(int c) {
        return isAsciiLowercase(c) || isAsciiUppercase(c);
    }

    private boolean isAsciiDigit(int c) {
        return c >= '0' && c <= '9';
    }

    private boolean isNameStart(int c) {
        return isAsciiLetter(c) || c == '_';
    }

    private boolean isNamePart(int c) {
        return isAsciiLetter(c) || isAsciiDigit(c) || c == '_';
    }

    // Tokens

    public Symbol getNextSymbol() throws LexerException {
        try {
            skipWhitespaceAndComments();

            int startLine = line;
            int startColumn = column + 1;
            int c = peek(0);

            if (c == -1) {
                return new Symbol(SymbolType.END, "END", startLine, startColumn);
            }

            if (isNameStart(c)) {
                return lexNameOrReservedWord(startLine, startColumn);
            }

            if (isAsciiDigit(c)) {
                return lexNumber(startLine, startColumn);
            }

            if (c == '.') {
                if (isAsciiDigit(peek(1))) {
                    return lexNumber(startLine, startColumn);
                }

                advance();
                return new Symbol(SymbolType.DELIMITER, ".", startLine, startColumn);
            }

            if (c == '"') {
                return lexString(startLine, startColumn);
            }

            return lexOperatorOrDelimiter(startLine, startColumn);

        } catch (IOException e) {
            throw new LexerException("I/O error while reading input: " + e.getMessage(), line, column);
        }
    }

    private Symbol lexNameOrReservedWord(int startLine, int startColumn) throws IOException {
        StringBuilder text = new StringBuilder();

        while (peek(0) != -1 && isNamePart(peek(0))) {
            text.append((char) advance());
        }

        String value = text.toString();
        SymbolType type = RESERVED.get(value);

        if (type == null) {
            type = isAsciiUppercase(value.charAt(0)) ? SymbolType.COLLECTION_NAME : SymbolType.ID;
        }

        Object content = type == SymbolType.BOOL ? Boolean.valueOf(value) : null;
        return new Symbol(type, value, content, startLine, startColumn);
    }

    private Symbol lexNumber(int startLine, int startColumn) throws IOException, LexerException {
        StringBuilder text = new StringBuilder();
        boolean isFloat = false;

        if (peek(0) == '.') {
            isFloat = true;
            text.append('0');
            text.append((char) advance());

            if (!isAsciiDigit(peek(0))) {
                throw new LexerException("Malformed float literal starting with '.'", startLine, startColumn);
            }

            while (isAsciiDigit(peek(0))) {
                text.append((char) advance());
            }
        } else {
            while (isAsciiDigit(peek(0))) {
                text.append((char) advance());
            }

            if (peek(0) == '.' && isAsciiDigit(peek(1))) {
                isFloat = true;
                text.append((char) advance());

                while (isAsciiDigit(peek(0))) {
                    text.append((char) advance());
                }
            }
        }

        try {
            if (isFloat) {
                float value = Float.parseFloat(text.toString());
                if (!Float.isFinite(value)) {
                    throw new LexerException("FLOAT literal out of range", startLine, startColumn);
                }
                return new Symbol(SymbolType.FLOAT, Float.toString(value), value, startLine, startColumn);
            }

            int value = Integer.parseInt(text.toString());
            return new Symbol(SymbolType.INT, Integer.toString(value), value, startLine, startColumn);

        } catch (NumberFormatException e) {
            String kind = isFloat ? "FLOAT" : "INT";
            throw new LexerException(kind + " literal out of range", startLine, startColumn);
        }
    }

    private Symbol lexString(int startLine, int startColumn) throws IOException, LexerException {
        advance();
        StringBuilder text = new StringBuilder();

        while (true) {
            int c = peek(0);

            if (c == -1 || c == '\n' || c == '\r') {
                throw new LexerException("Unterminated string literal", startLine, startColumn);
            }

            if (c == '"') {
                advance();
                break;
            }

            if (c == '\\') {
                advance();
                int escape = peek(0);

                if (escape == -1) {
                    throw new LexerException("Unterminated string literal", startLine, startColumn);
                }

                switch (escape) {
                    case 'n':
                        text.append('\n');
                        advance();
                        break;
                    case '\\':
                        text.append('\\');
                        advance();
                        break;
                    case '"':
                        text.append('"');
                        advance();
                        break;
                    default:
                        throw new LexerException("Invalid escape sequence '\\" + (char) escape + "'", line, column + 1);
                }
            } else {
                if (c < 32 || c > 126) {
                    throw new LexerException("Non-ASCII character in string literal", line, column + 1);
                }
                text.append((char) advance());
            }
        }

        String value = text.toString();
        return new Symbol(SymbolType.STRING, value, value, startLine, startColumn);
    }

    private Symbol lexOperatorOrDelimiter(int startLine, int startColumn) throws IOException, LexerException {
        int c = advance();

        switch (c) {
            case '(':
            case ')':
            case '{':
            case '}':
            case '[':
            case ']':
            case ';':
            case ',':
                return new Symbol(SymbolType.DELIMITER, String.valueOf((char) c), startLine, startColumn);

            case '+':
            case '*':
            case '%':
                return new Symbol(SymbolType.OPERATOR, String.valueOf((char) c), startLine, startColumn);

            case '-':
                if (peek(0) == '>') {
                    advance();
                    return new Symbol(SymbolType.OPERATOR, "->", startLine, startColumn);
                }
                return new Symbol(SymbolType.OPERATOR, "-", startLine, startColumn);

            case '/':
                return new Symbol(SymbolType.OPERATOR, "/", startLine, startColumn);

            case '=':
                if (peek(0) == '=') {
                    advance();
                    return new Symbol(SymbolType.OPERATOR, "==", startLine, startColumn);
                }
                if (peek(0) == '/' && peek(1) == '=') {
                    advance();
                    advance();
                    return new Symbol(SymbolType.OPERATOR, "=/=", startLine, startColumn);
                }
                return new Symbol(SymbolType.OPERATOR, "=", startLine, startColumn);

            case '<':
                if (peek(0) == '=') {
                    advance();
                    return new Symbol(SymbolType.OPERATOR, "<=", startLine, startColumn);
                }
                return new Symbol(SymbolType.OPERATOR, "<", startLine, startColumn);

            case '>':
                if (peek(0) == '=') {
                    advance();
                    return new Symbol(SymbolType.OPERATOR, ">=", startLine, startColumn);
                }
                return new Symbol(SymbolType.OPERATOR, ">", startLine, startColumn);

            case '&':
                if (peek(0) == '&') {
                    advance();
                    return new Symbol(SymbolType.OPERATOR, "&&", startLine, startColumn);
                }
                throw new LexerException("Unrecognised token '&'", startLine, startColumn);

            case '|':
                if (peek(0) == '|') {
                    advance();
                    return new Symbol(SymbolType.OPERATOR, "||", startLine, startColumn);
                }
                throw new LexerException("Unrecognised token '|'", startLine, startColumn);

            default:
                throw new LexerException("Unrecognised character '" + (char) c + "'", startLine, startColumn);
        }
    }
}