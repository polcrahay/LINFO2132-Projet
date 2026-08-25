import compiler.Lexer.Lexer;
import compiler.Lexer.LexerException;
import compiler.Lexer.Symbol;
import compiler.Lexer.SymbolType;

import org.junit.Test;

import java.io.FileReader;
import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class TestLexer {

    private List<Symbol> lexAll(String input) throws LexerException {
        Lexer lexer = new Lexer(new StringReader(input));
        List<Symbol> symbols = new ArrayList<>();

        Symbol symbol;
        do {
            symbol = lexer.getNextSymbol();
            symbols.add(symbol);
        } while (symbol.getType() != SymbolType.END);

        return symbols;
    }

    @Test
    public void testNamesAndReservedWords() throws LexerException {
        List<Symbol> symbols = lexAll("final INT abc _12s myVar Point ARRAY true false");

        assertEquals(SymbolType.KEYWORD, symbols.get(0).getType());
        assertEquals("final", symbols.get(0).getTxt());

        assertEquals(SymbolType.TYPE, symbols.get(1).getType());
        assertEquals("INT", symbols.get(1).getTxt());

        assertEquals(SymbolType.ID, symbols.get(2).getType());
        assertEquals("abc", symbols.get(2).getTxt());

        assertEquals(SymbolType.ID, symbols.get(3).getType());
        assertEquals("_12s", symbols.get(3).getTxt());

        assertEquals(SymbolType.ID, symbols.get(4).getType());
        assertEquals("myVar", symbols.get(4).getTxt());

        assertEquals(SymbolType.COLLECTION_NAME, symbols.get(5).getType());
        assertEquals("Point", symbols.get(5).getTxt());

        assertEquals(SymbolType.KEYWORD, symbols.get(6).getType());

        assertEquals(SymbolType.BOOL, symbols.get(7).getType());
        assertEquals(Boolean.TRUE, symbols.get(7).getContent());

        assertEquals(SymbolType.BOOL, symbols.get(8).getType());
        assertEquals(Boolean.FALSE, symbols.get(8).getContent());

        assertEquals(SymbolType.END, symbols.get(9).getType());
    }

    @Test
    public void testNumbers() throws LexerException {
        List<Symbol> symbols = lexAll(".234 00042 3.24 0 5.0");

        assertEquals(SymbolType.FLOAT, symbols.get(0).getType());
        assertEquals("0.234", symbols.get(0).getTxt());
        assertEquals(0.234f, (Float) symbols.get(0).getContent(), 0.000001f);

        assertEquals(SymbolType.INT, symbols.get(1).getType());
        assertEquals("42", symbols.get(1).getTxt());
        assertEquals(42, symbols.get(1).getContent());

        assertEquals(SymbolType.FLOAT, symbols.get(2).getType());
        assertEquals(3.24f, (Float) symbols.get(2).getContent(), 0.000001f);
    }

    @Test
    public void testStrings() throws LexerException {
        List<Symbol> symbols = lexAll("\"Hello\\nworld\" \"a\\\\b\" \"say \\\"hi\\\"\"");

        assertEquals("Hello\nworld", symbols.get(0).getContent());
        assertEquals("STRING:Hello\\nworld", symbols.get(0).toString());
        assertEquals("a\\b", symbols.get(1).getContent());
        assertEquals("say \"hi\"", symbols.get(2).getContent());
    }

    @Test
    public void testOperatorsAndDelimiters() throws LexerException {
        List<Symbol> symbols = lexAll(
                "= + - * / % == =/= < > <= >= ( ) { } [ ] . && || ; , ->"
        );

        String[] expected = {
                "=", "+", "-", "*", "/", "%",
                "==", "=/=", "<", ">", "<=", ">=",
                "(", ")", "{", "}", "[", "]", ".",
                "&&", "||", ";", ",", "->"
        };

        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], symbols.get(i).getTxt());
        }

        assertEquals(SymbolType.END, symbols.get(expected.length).getType());
    }

    @Test
    public void testWhitespaceCommentsAndPositions() throws LexerException {
        List<Symbol> symbols = lexAll(
                "INT x = 12;\n"
                        + "# this comment is ignored\n"
                        + "  FLOAT y=.5;"
        );

        assertEquals("INT", symbols.get(0).getTxt());
        assertEquals("x", symbols.get(1).getTxt());
        assertEquals("=", symbols.get(2).getTxt());
        assertEquals("12", symbols.get(3).getTxt());
        assertEquals(";", symbols.get(4).getTxt());

        Symbol floatType = symbols.get(5);
        assertEquals(SymbolType.TYPE, floatType.getType());
        assertEquals("FLOAT", floatType.getTxt());
        assertEquals(3, floatType.getLigne());
        assertEquals(3, floatType.getColonne());
    }

    @Test
    public void testWholeExample() throws Exception {
        try (Reader reader = new FileReader("code_example.txt")) {
            Lexer lexer = new Lexer(reader);
            Symbol symbol;
            int numberOfTokens = 0;

            do {
                symbol = lexer.getNextSymbol();
                numberOfTokens++;
            } while (symbol.getType() != SymbolType.END);

            assertEquals(SymbolType.END, symbol.getType());
            assertTrue(numberOfTokens > 100);
        }
    }

    @Test
    public void testInvalidCharacters() {
        assertThrows(LexerException.class,
                () -> new Lexer(new StringReader("@")).getNextSymbol());

        assertThrows(LexerException.class,
                () -> new Lexer(new StringReader("&")).getNextSymbol());

        assertThrows(LexerException.class,
                () -> new Lexer(new StringReader("|")).getNextSymbol());

        assertThrows(LexerException.class,
                () -> new Lexer(new StringReader("éclair")).getNextSymbol());
    }

    @Test
    public void testInvalidStrings() {
        assertThrows(LexerException.class,
                () -> new Lexer(new StringReader("\"bad\\tstring\"")).getNextSymbol());

        assertThrows(LexerException.class,
                () -> new Lexer(new StringReader("\"never closed")).getNextSymbol());
    }

    @Test
    public void testIntegerOverflow() {
        LexerException exception = assertThrows(
                LexerException.class,
                () -> new Lexer(new StringReader("999999999999999999999")).getNextSymbol()
        );

        assertTrue(exception.getMessage().contains("INT literal out of range"));
    }
}