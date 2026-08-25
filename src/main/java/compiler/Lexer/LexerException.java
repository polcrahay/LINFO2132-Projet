package compiler.Lexer;
public class LexerException extends Exception {

     public LexerException(String error_message,int ligne,int colonne){
         super(error_message+" at line and column "+ligne+":"+colonne);
     }

    }

