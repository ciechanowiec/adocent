package eu.ciechanowiec.adocent.conformance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The string literals and text blocks a Java source writes, decoded as the compiler decodes them.
 *
 * <p>Comments and character literals are passed over, so a quotation mark inside either opens
 * nothing. A text block loses its incidental indentation before its escapes are translated.
 *
 * @param source the text of one Java source file
 */
record JavaStringLiterals(String source) {

    private static final String LINE_END = "\n";

    private static final String BLOCK_COMMENT_END = "*/";

    private static final int ESCAPED = 2;

    private static final char ESCAPE = '\\';

    /**
     * Gives the decoded literals in source order.
     *
     * @return the value of every string literal and text block
     */
    List<String> values() {
        List<String> found = new ArrayList<>();
        int index = 0;
        while (index < this.source().length()) {
            index = this.past(index, found);
        }
        return List.copyOf(found);
    }

    private int past(int index, List<String> found) {
        return switch (this.opening(index)) {
            case LINE_COMMENT -> this.after(index, LINE_END);
            case BLOCK_COMMENT -> this.after(index + Opening.BLOCK_COMMENT.marker().length(), BLOCK_COMMENT_END);
            case TEXT_BLOCK -> this.textBlock(index, found);
            case STRING -> this.stringLiteral(index, found);
            case CHARACTER -> this.closing(index + 1, Opening.CHARACTER.marker()) + 1;
            case CODE -> index + 1;
        };
    }

    private Opening opening(int index) {
        return Arrays.stream(Opening.values()).filter(opening -> this.source().startsWith(opening.marker(), index))
            .findFirst().orElseThrow();
    }

    private int after(int index, String end) {
        int found = this.source().indexOf(end, index);
        return found < 0 ? this.source().length() : found + end.length();
    }

    private int textBlock(int index, List<String> found) {
        String delimiter = Opening.TEXT_BLOCK.marker();
        int end = this.closing(index + delimiter.length(), delimiter);
        String content = this.source().substring(this.source().indexOf(LINE_END, index) + 1, end);
        found.add(content.stripIndent().translateEscapes());
        return end + delimiter.length();
    }

    private int stringLiteral(int index, List<String> found) {
        int end = this.closing(index + 1, Opening.STRING.marker());
        found.add(this.source().substring(index + 1, end).translateEscapes());
        return end + 1;
    }

    private int closing(int from, String delimiter) {
        int index = from;
        while (!this.source().startsWith(delimiter, index)) {
            index += this.source().charAt(index) == ESCAPE ? ESCAPED : 1;
        }
        return index;
    }

    /**
     * What a position in a Java source opens, tried in this order.
     */
    private enum Opening {

        /**
         * A comment running to the end of its line.
         */
        LINE_COMMENT("//"),

        /**
         * A comment running to its closing marker, a documentation comment among them.
         */
        BLOCK_COMMENT("/*"),

        /**
         * A text block, whose three quotation marks would otherwise read as an empty string.
         */
        TEXT_BLOCK("\"\"\""),

        /**
         * A string literal.
         */
        STRING("\""),

        /**
         * A character literal, which may hold a quotation mark.
         */
        CHARACTER("'"),

        /**
         * Anything else, which every position opens.
         */
        CODE("");

        private final String marker;

        Opening(String marker) {
            this.marker = marker;
        }

        String marker() {
            return this.marker;
        }
    }
}
