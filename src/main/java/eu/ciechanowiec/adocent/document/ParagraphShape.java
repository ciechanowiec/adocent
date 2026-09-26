package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.Optional;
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
 * @param language  the optional language for bounded finite-clause recognition
 */
public record ParagraphShape(Paragraph paragraph, Optional<Language> language) {

    private static final Set<Character> TERMINATION = Set.of('.', '!', '?');

    /**
     * Preserves the source-shape reading for callers without a document language.
     *
     * @param paragraph the paragraph to classify
     */
    public ParagraphShape(Paragraph paragraph) {
        this(paragraph, Optional.empty());
    }

    /**
     * Uses the document language for definite finite clauses despite incomplete casing or punctuation.
     *
     * @param paragraph        the paragraph to classify
     * @param selectedLanguage the document language
     */
    public ParagraphShape(Paragraph paragraph, Language selectedLanguage) {
        this(paragraph, Optional.of(selectedLanguage));
    }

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
        boolean independent = !onItemLine || this.sentenceShaped()
            || this.language().filter(selected -> new ClauseShape(selected).finite(this.paragraph().text()))
                .isPresent();
        return this.paragraph().cell().isEmpty() && independent;
    }

    private boolean sentenceShaped() {
        String text = this.paragraph().text().strip();
        return !text.isEmpty()
            && Character.isUpperCase(text.codePointAt(0))
            && TERMINATION.contains(text.charAt(text.length() - 1));
    }
}
