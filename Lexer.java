package PlainEnglish;

import java.util.LinkedList;

public class Lexer {
    public Lexer(String input) {
        // normalize the windows/mac line endings so lexer only sees only '\n'
        input = input.replace("\r\n", "\n").replace("\r", "\n");
        tm = new TextManager(input);
    }

    private final TextManager tm;

    // lexer 2's state
    private int line = 1;
    private int col = 1;
    private int indentLevel = 0;
    private boolean atLineStart = true;

    // the tokens that we "owe" (the INDENT/DEDENT) before next real token
    private final LinkedList<Token> pending = new LinkedList<>();


    // main lexer
    public LinkedList<Token> lex() throws SyntaxErrorException {
        LinkedList<Token> tokens = new LinkedList<>();

        while (!tm.isAtEnd()) {

            // if already "owe" tokens (INDENT/DEDENT), release those first
            if (!pending.isEmpty()) {
                tokens.add(pending.removeFirst());
                continue;
            }

            // at the start of the line, handle the indentation (it fills pending if necessary)
            if (atLineStart) {
                handleIndentation();
                if (!pending.isEmpty()) continue;
            }

            // it skips normal spaces/tabs (not the indentation logic)
            if (peek() == ' ' || peek() == '\t') {
                consume(); // it updates the col
                continue;
            }

            // the NEWLINE token for '\n'
            if (peek() == '\n') {
                int startLine = line;
                int startCol = col;
                consume(); // it updates both the line and col + sets atLineStart
                tokens.add(new Token(Token.TokenTypes.NEWLINE, startLine, startCol));
                continue;
            }

            // it blocks the comment /* ... */
            if (peek() == '/' && peek(1) == '*') {
                skipBlockComment();
                continue;
            }

            // it's the string literal "..."
            if (peek() == '"') {
                tokens.add(readStringLiteral());
                continue;
            }

            // it's the number
            if (Character.isDigit(peek())) {
                tokens.add(readNumberToken());
                continue;
            }

            // it's the punctuation / the operators
            Token punct = readPunctuationOrOperator();
            if (punct != null) {
                tokens.add(punct);
                continue;
            }

            // it's the word (keyword or the identifier)
            int tokenLine = line;
            int tokenCol = col + 1;
            String word = readWord();

            if (word.isEmpty()) {
                // if it can't form a token, then it's an unknown character
                throw new SyntaxErrorException("unknown character:  " + peek(), line, col);
            }
            tokens.add(makeWordToken(word, tokenLine, tokenCol));
        }

        // the implicit NEWLINE at EOF if necessary
        if (tokens.isEmpty() || tokens.getLast().Type != Token.TokenTypes.NEWLINE) {
            tokens.add(new Token(Token.TokenTypes.NEWLINE, line, col));
        }

        // if the file ends, then release the remaining DEDENTs to return to indent 0
        while (indentLevel > 0) {
            tokens.add(new Token(Token.TokenTypes.DEDENT, line, col));
            indentLevel--;
        }

        // the final NEWLINE after the DEDENT(s)
        tokens.add(new Token(Token.TokenTypes.NEWLINE, line, col));

        return tokens;

    }

    // helpers

    private char peek() {
        return tm.peekCharacter();
    }


    private char peek(int distance) {
        return tm.peekCharacter(distance);
    }


    // it consumes one character and updates line/col/atLineStart in the most correct way as possible
    private char consume() {
        char c = tm.getCharacter();

        // normalize the CR -> newline
        if (c == '\r') c = '\n';

        if (c == '\n') {
            line++;
            col = 1; // the 1-based column at new line start
            atLineStart = true;
            return c;
        }
        // it expands tabs everywhere (not only indentation)
        if (c == '\t') {
            col += 4; // it assumes spec uses tab = 4 spaces
        } else {
            col += 1;
        }

        atLineStart = false;
        return c;
    }

    // word

    private String readWord() {
        StringBuilder sb = new StringBuilder();

        // it reads letters
        while (!tm.isAtEnd()) {
            char c = peek();

            // it stops on whitespace/newline
            if (c == ' ' || c == '\t' || c == '\n') break;

            // it stops the punctuation that shouldn't be part of the word
            if (",()+-*/%<>=!".indexOf(c) != -1) break;

            // it stops at quote or comment start
            if (c == '"' || (c == '/' && peek(1) == '*')) break;

            sb.append(consume());
        }

        return sb.toString();
    }

    // number

    private Token readNumberToken() {
        int startLine = line;
        int startCol = col + 1;

        StringBuilder sb = new StringBuilder();

        // the digits before the decimal
        while (!tm.isAtEnd() && Character.isDigit(peek())) {
            sb.append(consume());
        }

        // the optional decimal part: .digits
        if (!tm.isAtEnd() && peek() == '.' && Character.isDigit(peek(1))) {
            sb.append(consume()); // consume '.'
            while (!tm.isAtEnd() && Character.isDigit(peek())) {
                sb.append(consume());
            }
        }

        return new Token(Token.TokenTypes.NUMBER, startLine, startCol, sb.toString());

    }

    // punctuation/operators

    private Token readPunctuationOrOperator() {
        int startLine = line;
        int startCol = col + 1;

        char c = peek();
        char n = tm.isAtEnd() ? '\0' : peek(1);

        // the two char operations first

        if (c == '=' && n == '=') { consume(); consume(); return new Token(Token.TokenTypes.DOUBLEEQUAL, startLine, startCol); }
        if (c == '!' && n == '=') { consume(); consume(); return new Token(Token.TokenTypes.NOTEQUAL, startLine, startCol); }
        if (c == '<' && n == '=') { consume(); consume(); return new Token(Token.TokenTypes.LESSTHANEQUAL, startLine, startCol); }
        if (c == '>' && n == '=') { consume(); consume(); return new Token(Token.TokenTypes.GREATERTHANEQUAL, startLine, startCol); }


        // single-char
        switch (c) {
            case ',': consume(); return new Token(Token.TokenTypes.COMMA, startLine, startCol);
            case '+': consume(); return new Token(Token.TokenTypes.PLUS, startLine, startCol);
            case '-': consume(); return new Token(Token.TokenTypes.HYPHEN, startLine, startCol);
            case '*': consume(); return new Token(Token.TokenTypes.ASTERISK, startLine, startCol);
            case '/': consume(); return new Token(Token.TokenTypes.SLASH, startLine, startCol);
            case '%': consume(); return new Token(Token.TokenTypes.PERCENT, startLine, startCol);

            case '(': consume(); return new Token(Token.TokenTypes.OPENPAREN, startLine, startCol);
            case ')': consume(); return new Token(Token.TokenTypes.CLOSEPAREN, startLine, startCol);

            case '<': consume(); return new Token(Token.TokenTypes.LESSTHAN, startLine, startCol);
            case '>': consume(); return new Token(Token.TokenTypes.GREATERTHAN, startLine, startCol);

            default: return null;

        }
    }

    // string literal
    private Token readStringLiteral() throws SyntaxErrorException {
        int startLine = line;
        int startCol = col + 1;

        consume(); // it's the opening quote

        StringBuilder sb = new StringBuilder();
        while (!tm.isAtEnd()) {
            if (peek() == '"') {
                consume(); // it's the closing quote
                return new Token(Token.TokenTypes.STRINGLITERAL, startLine, startCol, sb.toString());
            }
            sb.append(consume()); // it includes '\n' and will update the line/col
        }
        // EOL before the closing quote
        throw new SyntaxErrorException("unterminated string literal", startLine, startCol);
    }

    // blocks
    private void skipBlockComment() throws SyntaxErrorException {
        int startLine = line;
        int startCol = col;

        consume(); // /
        consume(); // *

        while (!tm.isAtEnd()) {
            if (peek() == '*' && peek(1) == '/') {
                consume();  // *
                consume();  // /
                return;
            }
            consume(); // it may include the newlines
        }

        // EOL before the closing quote
        throw new SyntaxErrorException("unterminated string literal", startLine, startCol);
    }

    // indentation
    private void handleIndentation() throws SyntaxErrorException {
        int startLine = line;
        int startCol = col; // this should be 0 at line start
        int spaces = 0;


        // count the spaces/tabs that are at the start of the line
        while (!tm.isAtEnd()) {
            if (peek() == ' ') {
                consume();
                spaces++;
            } else if (peek() == '\t') {
                consume();
                spaces += 4;
            } else break;
        }

        // the blank line: if the next char is '\n', do not change the indent
        if (!tm.isAtEnd() && peek() == '\n') return;

        if (spaces % 4 != 0) {
            throw new SyntaxErrorException("indentation must be multiple of 4 spaces", line, col);
        }

        int newIndent = spaces / 4;

        while (newIndent > indentLevel) {
            pending.add(new Token(Token.TokenTypes.INDENT, startLine, startCol));
            indentLevel++;
        }

        while (newIndent < indentLevel) {
            pending.add(new Token(Token.TokenTypes.DEDENT, startLine, startCol));
            indentLevel--;
        }

        // now past the indentation stage
        atLineStart = false;
    }

    private Token makeWordToken(String word, int tokenLine, int tokenCol) {
        switch (word.toLowerCase()) {
            case "to":    return new Token(Token.TokenTypes.TO, tokenLine, tokenCol);
            case "a":     return new Token(Token.TokenTypes.A, tokenLine, tokenCol);
            case "with":  return new Token(Token.TokenTypes.WITH, tokenLine, tokenCol);
            case "named": return new Token(Token.TokenTypes.NAMED, tokenLine, tokenCol);
            case "an":    return new Token(Token.TokenTypes.AN, tokenLine, tokenCol);
            case "is":    return new Token(Token.TokenTypes.IS, tokenLine, tokenCol);
            case "if":    return new Token(Token.TokenTypes.IF, tokenLine, tokenCol);
            case "else":  return new Token(Token.TokenTypes.ELSE, tokenLine, tokenCol);
            case "loop":  return new Token(Token.TokenTypes.LOOP, tokenLine, tokenCol);
            case "set":   return new Token(Token.TokenTypes.SET, tokenLine, tokenCol);
            case "make":  return new Token(Token.TokenTypes.MAKE, tokenLine, tokenCol);
            case "of":    return new Token(Token.TokenTypes.OF, tokenLine, tokenCol);
            case "true":  return new Token(Token.TokenTypes.TRUE, tokenLine, tokenCol);
            case "false": return new Token(Token.TokenTypes.FALSE, tokenLine, tokenCol);
            case "and":   return new Token(Token.TokenTypes.AND, tokenLine, tokenCol);
            case "or":    return new Token(Token.TokenTypes.OR, tokenLine, tokenCol);
            case "not":   return new Token(Token.TokenTypes.NOT, tokenLine, tokenCol);

            default:
                return new Token(Token.TokenTypes.IDENTIFIER, tokenLine, tokenCol, word);

        }
    }
}

