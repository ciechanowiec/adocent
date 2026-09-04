package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Paragraph;
import java.util.Set;

/**
 * Whether one paragraph stands as a sentence of its own or continues the wording that introduces it.
 *
 * <p>Text written directly in a table cell, or on the line of a list item, continues the wording
 * above it: it opens in lowercase, ends without a period as readily as not, and leans on that
 * wording for a subject it never states. A numbered paragraph is written on the line of a list item
 * too, and it does neither, so a list item whose text opens with a capital letter and ends with a
 * termination mark is read as the sentence it is. A rule that judges how a sentence opens, how it
 * ends, or the subject it states reads a standing paragraph and leaves a fragment alone, while a rule
 * about wording reads both.
 *
 * @param paragraph the paragraph to read the shape of
 */
public record ParagraphShape(Paragraph paragraph) {

    private static final Set<Character> TERMINATION = Set.of('.', '!', '?');

    /**
     * Tells whether the paragraph stands as a sentence of its own.
     *
     * @return whether it does
     */
    public boolean standing() {
        boolean onItemLine = this.paragraph()
            .listItem()
            .filter(item -> item.span().startLine() == this.paragraph().span().startLine())
            .isPresent();
        return this.paragraph().cell().isEmpty() && (!onItemLine || this.sentenceShaped());
    }

    private boolean sentenceShaped() {
        String text = this.paragraph().text().strip();
        return !text.isEmpty()
            && Character.isUpperCase(text.codePointAt(0))
            && TERMINATION.contains(text.charAt(text.length() - 1));
    }
}
