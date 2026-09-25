package eu.ciechanowiec.adocent.rule.convention;

import java.util.regex.Pattern;

/**
 * Where a written calculation may begin and end on a line of wording.
 *
 * <p>A calculation is compared only when it stands on its own. One cut out of a longer expression,
 * of an identifier, a version, a date or a time, or out of wording the masked view has partly
 * blanked, would be compared with operands it does not have. So the character right before a
 * calculation has to be a space, an opening bracket or quotation mark, a table cell separator or an
 * emphasis mark, the nearest earlier character may not continue an expression, and no operator and
 * operand may follow the last number read.
 *
 * <p>A paragraph may wrap in the middle of a calculation. So a calculation that opens a line is not
 * read after a line ending in an operator, a calculation that closes a line is not read before a
 * line opening with one, and an operator ending a line always continues the calculation before it.
 *
 * @param text         the masked wording of one line
 * @param joinedBefore whether the line before ends in an operator that the line may continue
 * @param joinedAfter  whether the line after opens with an operator that may continue the line
 * @param wordedAfter  whether the line after continues the line and opens with a word
 */
record CalculationEdges(String text, boolean joinedBefore, boolean joinedAfter, boolean wordedAfter) {

    private static final SymbolSet SPACES = new SymbolSet(Pattern.compile("[ \\t\\x{00A0}\\x{202F}]"));

    private static final SymbolSet EMPHASIS = new SymbolSet(Pattern.compile("[*_]"));

    private static final SymbolSet OPENERS = new SymbolSet(
        Pattern.compile("[(\\[{|\"'\\x{201C}\\x{201D}\\x{201E}\\x{2018}\\x{2019}\\x{00AB}\\x{00BB}]")
    );

    private static final SymbolSet CONTINUING = new SymbolSet(
        Pattern.compile("[)%+\\-\\x{2212}\\x{00D7}*\\x{00B7}\\x{22C5}/\\x{00F7}^]")
    );

    private static final SymbolSet FREE_OPERATORS = new SymbolSet(
        Pattern.compile("[+\\x{2212}\\x{00D7}*\\x{00B7}\\x{22C5}/\\x{00F7}=]")
    );

    private static final SymbolSet SPACED_OPERATORS = new SymbolSet(Pattern.compile("[\\-x:]"));

    private static final SymbolSet SIGNS = new SymbolSet(Pattern.compile("[\\-\\x{2212}]"));

    private static final SymbolSet WORDED = new SymbolSet(Pattern.compile("[\\p{L}\\x{2030}\\x{2031}]"));

    private static final SymbolSet WORDED_LINE = new SymbolSet(Pattern.compile("[\\p{L}%\\x{2030}\\x{2031}]"));

    private static final SymbolSet WRAPPING = new SymbolSet(
        Pattern.compile("[+\\-\\x{2212}\\x{00D7}*\\x{00B7}\\x{22C5}/\\x{00F7}=]")
    );

    /**
     * Tells whether a character is a space inside a line.
     *
     * @param character the character
     * @return whether it is a space, a tab or a no-break space
     */
    static boolean blank(char character) {
        return SPACES.holds(character);
    }

    /**
     * Tells whether a line of wording ends in a character that a wrapped calculation continues past.
     *
     * @param wording the masked wording of the line
     * @return whether its last character that is not a space is an operator or an equals sign
     */
    static boolean wrapsAfter(String wording) {
        String written = wording.strip();
        return !written.isEmpty() && WRAPPING.holds(written.charAt(written.length() - 1));
    }

    /**
     * Tells whether a line of wording opens with a word or a percent or per-mille sign, past spaces
     * and emphasis marks. A percent sign opening the line makes the result that ends the line before
     * it a percentage, which the reading of that line alone cannot see.
     *
     * @param wording the masked wording of the line
     * @return whether its first character that is neither a space nor an emphasis mark is a letter
     *         or a per-mille sign
     */
    static boolean wordsBefore(String wording) {
        CalculationEdges line = new CalculationEdges(wording, false, false, false);
        int first = line.unemphasized(line.skipped(0), 1);
        return first < wording.length() && WORDED_LINE.holds(wording.charAt(first));
    }

    /**
     * Tells whether a line of wording opens with a character that continues a calculation wrapped
     * onto it.
     *
     * @param wording the masked wording of the line
     * @return whether its first character that is not a space is an operator or an equals sign
     */
    static boolean wrapsBefore(String wording) {
        String written = wording.strip();
        return !written.isEmpty() && WRAPPING.holds(written.charAt(0));
    }

    /**
     * Tells whether a calculation may begin at a position.
     *
     * @param at the index of the first character of the calculation
     * @return whether the wording before that position leaves the calculation standing on its own
     */
    boolean opens(int at) {
        int before = this.unemphasized(at - 1, -1);
        if (before < 0) {
            return !this.joinedBefore();
        }
        char previous = this.text().charAt(before);
        return blank(previous) ? this.detached(before) : OPENERS.holds(previous);
    }

    /**
     * Tells whether a calculation read up to a position ends there.
     *
     * @param end the index just past the last character read
     * @return whether nothing attached and no further operation follows
     */
    boolean closes(int end) {
        return !NumberNotation.attached(this.text(), end) && !this.continued(this.unemphasized(end, 1));
    }

    /**
     * Tells whether a word follows a position, past emphasis marks and spaces.
     *
     * <p>A word after a stated result may change its magnitude, as a unit, a scale such as million
     * or a percentage point does, so a result a word follows is not compared. A result that ends the
     * line is followed by the first word of the line after it when that line continues the text.
     *
     * @param end the index just past a stated result
     * @return whether a letter or a per-mille sign stands next
     */
    boolean named(int end) {
        int next = this.unemphasized(this.skipped(this.unemphasized(end, 1)), 1);
        return next < this.text().length() ? WORDED.holds(this.text().charAt(next)) : this.wordedAfter();
    }

    /**
     * Gives the first position at or after one that holds no space.
     *
     * @param at the index to start from
     * @return the index of the first character that is not a space, or the length of the line
     */
    int skipped(int at) {
        int position = at;
        while (position < this.text().length() && blank(this.text().charAt(position))) {
            position += 1;
        }
        return position;
    }

    private int unemphasized(int from, int step) {
        int position = from;
        while (this.emphasis(position)) {
            position += step;
        }
        return position;
    }

    private boolean emphasis(int at) {
        return at >= 0 && at < this.text().length() && EMPHASIS.holds(this.text().charAt(at));
    }

    /*
     * The nearest earlier character is read past the spaces before the calculation. A digit, a
     * closing parenthesis, a percent sign or an operator there continues an expression. An equals
     * sign or a colon introduces the calculation only after a word: the name of a quantity or a
     * label written hard against its colon. A lone x is a multiplication sign.
     */
    private boolean detached(int space) {
        int nearest = this.nearest(space);
        boolean first = nearest < 0 && !this.joinedBefore();
        boolean introduced = nearest >= 0 && !this.continues(nearest) && this.introduces(nearest);
        return first || introduced;
    }

    private boolean continues(int at) {
        char previous = this.text().charAt(at);
        return Character.isDigit(previous) || CONTINUING.holds(previous) || this.lone(at);
    }

    private boolean introduces(int at) {
        return switch (this.text().charAt(at)) {
            case '=' -> this.worded(at);
            case ':' -> at > 0 && !blank(this.text().charAt(at - 1));
            default -> true;
        };
    }

    private boolean lone(int at) {
        boolean worded = at > 0 && Character.isLetter(this.text().charAt(at - 1));
        return this.text().charAt(at) == 'x' && !worded;
    }

    private boolean worded(int sign) {
        int nearest = this.nearest(sign);
        return nearest >= 0 && Character.isLetter(this.text().charAt(nearest));
    }

    private int nearest(int from) {
        int position = from - 1;
        while (position >= 0 && blank(this.text().charAt(position))) {
            position -= 1;
        }
        return position;
    }

    private boolean continued(int end) {
        int next = this.skipped(end);
        if (next >= this.text().length()) {
            return this.joinedAfter();
        }
        return this.operatorAt(next, next > end) && this.operandAt(this.skipped(next + 1));
    }

    private boolean operatorAt(int at, boolean spacedBefore) {
        char symbol = this.text().charAt(at);
        boolean spaced = spacedBefore && at + 1 < this.text().length() && blank(this.text().charAt(at + 1));
        boolean bounded = spaced && SPACED_OPERATORS.holds(symbol);
        return FREE_OPERATORS.holds(symbol) || bounded;
    }

    /*
     * An operator ending the line is taken to continue on the next line, so it continues the
     * calculation as surely as an operand written after it does.
     */
    private boolean operandAt(int at) {
        if (at >= this.text().length()) {
            return true;
        }
        char first = this.text().charAt(at);
        boolean signed = SIGNS.holds(first) && at + 1 < this.text().length()
            && Character.isDigit(this.text().charAt(at + 1));
        return Character.isDigit(first) || first == '(' || signed;
    }
}
