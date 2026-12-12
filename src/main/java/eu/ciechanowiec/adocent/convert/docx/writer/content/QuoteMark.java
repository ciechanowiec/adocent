package eu.ciechanowiec.adocent.convert.docx.writer.content;

/**
 * The quotation marks quoted text stands inside.
 *
 * <p>Quotations alternate between double and single marks as they nest, and the marks are the
 * typographic ones whatever language the document is written in.
 */
public enum QuoteMark {

    /**
     * Double marks, for a quotation that stands in no other.
     */
    DOUBLE(0x201C, 0x201D),

    /**
     * Single marks, for a quotation inside a quotation.
     */
    SINGLE(0x2018, 0x2019);

    private static final int ALTERNATION = 2;

    private final String opening;

    private final String closing;

    QuoteMark(int opening, int closing) {
        this.opening = Character.toString(opening);
        this.closing = Character.toString(closing);
    }

    /**
     * Gives the mark that opens a quotation.
     *
     * @return the opening mark
     */
    public String opening() {
        return this.opening;
    }

    /**
     * Gives the mark that closes a quotation.
     *
     * @return the closing mark
     */
    public String closing() {
        return this.closing;
    }

    /**
     * Gives the marks of a quotation nested this deep.
     *
     * @param depth how many quotations the quotation stands inside
     * @return the marks it is written with
     */
    public static QuoteMark nested(int depth) {
        return depth % ALTERNATION == 0 ? DOUBLE : SINGLE;
    }
}
