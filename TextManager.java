package PlainEnglish;

public class TextManager
{
    // the attributes
    private final /*readonly*/ String text;
    private int position;

    // the constructor: TextManager(String)
    public TextManager(String input)
    {
        position = 0;
        text = input;
    }

    // the operation: +isAtEnd() : the boolean
    public boolean isAtEnd() {
        return position >= text.length();
    }

    // the operation: +peekCharacter() : the char
    public char peekCharacter() {
        if (isAtEnd()) {
            return '\0'; // the purpose of the null character is to help signal the end
        }
        return text.charAt(position);
    }

    // the operation: +peekCharacter() : the char
    public char peekCharacter(int distance) {
        int index = position + distance;
        if (index >= text.length()) {
            return '\0';
        }
        return text.charAt(index);
    }

    // the operation: +getCharacter() : the char
    public char getCharacter() {
        if (isAtEnd()) {
            return '\0';
        }
        char c = text.charAt(position);
        position++; // the purpose of this is to mutate state, in other words, moves forward
        return c;
    }
}

