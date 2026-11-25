package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.vocabulary.TermText;

/**
 * The clause boundary that may follow a written-out positive form, read past the inline markup that
 * closes on it.
 *
 * <p>A positive form at the end of its clause can't contract: {@code keeps it as it is.} has no
 * spoken {@code it's.}. The clause ends at a comma, period, semicolon, colon, question mark or
 * exclamation mark, at the end of the paragraph, and where a parenthesis opens right after the form,
 * as in {@code keeps it as it is (unsorted)}. Inline markup often closes between the form and that
 * boundary, as the {@code ]} of {@code xref:#id[keeps it as it is].}, the {@code ^]} of a link that
 * opens in a new window, and the {@code >>} of {@code <<id,as it is>>}. Masking blanks those
 * delimiters, so the boundary would stand one space away from the form. The delimiters that touch the
 * form are therefore passed over in the written source, and the boundary is read in the wording right
 * after them. Content the wording masks, such as a monospaced span or a URL, is not a boundary.
 *
 * @param written the expanded original source
 * @param wording the same-position author wording, with protected content masked and valid italic
 *                delimiters blanked
 */
record ClauseEnd(String written, String wording) {

    private static final String BOUNDARIES = ",.;:?!";

    private static final String CLOSERS = "]^>*_#";

    private static final String PARENTHESIS = " (";

    /**
     * Reads the source beside its author wording with the wording's italic delimiters blanked.
     *
     * @param written the expanded original source
     * @param wording the same-position author wording, with protected content masked
     * @return the reading of clause boundaries in that text
     */
    static ClauseEnd of(String written, String wording) {
        return new ClauseEnd(written, new TermText(wording).unmarked());
    }

    /**
     * Tells whether a clause boundary follows the form that ends at an offset.
     *
     * @param end the zero-based offset just after the form in the expanded text
     * @return whether the clause of that form ends there
     */
    boolean after(int end) {
        int next = end;
        while (next < this.written().length() && CLOSERS.indexOf(this.written().charAt(next)) >= 0) {
            next += 1;
        }
        boolean punctuated = next < this.wording().length() && BOUNDARIES.indexOf(this.wording().charAt(next)) >= 0;
        return punctuated || this.wording().startsWith(PARENTHESIS, next) || this.paragraphEnds(next);
    }

    /*
     * Only whitespace may follow on the written line, so a masked complement at the end of a line,
     * such as a monospaced value, is not read as the end of the paragraph.
     */
    private boolean paragraphEnds(int from) {
        int lineEnd = this.lineEnd(from);
        if (!this.written().substring(from, lineEnd).isBlank()) {
            return false;
        }
        int following = Math.min(lineEnd + 1, this.wording().length());
        return this.wording().substring(following, this.lineEnd(following)).isBlank();
    }

    private int lineEnd(int from) {
        int found = this.written().indexOf('\n', from);
        return found < 0 ? this.written().length() : found;
    }
}
