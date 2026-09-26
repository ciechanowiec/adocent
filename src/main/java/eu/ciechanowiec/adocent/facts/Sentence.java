package eu.ciechanowiec.adocent.facts;

import java.util.List;

/**
 * One sentence of the document, read both as written and as the author wording a reader reads.
 *
 * <p>The text is the sentence as written, markup included, after attribute references have been
 * filled in. The wording is the same sentence read through the author-wording view the built-in
 * wording rules read: a macro, a URL, a monospaced span, an attribute reference, an anchor, the
 * target of a cross reference, a footnote written inside the sentence and the metadata of a
 * bibliography entry are all left out, while the words a cross reference or a link shows are kept.
 * The words are the words of that wording, each with its own span, so a rule matching words never
 * matches markup and places each finding at the word it objects to.
 *
 * <p>The span covers the sentence as its author wrote it, footnotes written inside it included.
 *
 * @param text      the sentence as written, markup included, with attribute references filled in
 * @param wording   the author wording of the sentence, its whitespace runs folded to single spaces,
 *                  empty when the sentence carries no author wording
 * @param words     the words of the wording, in the order they are written, each with its own span
 * @param placement where the sentence is written
 * @param span      the place in the sources the sentence was written at
 */
public record Sentence(String text, String wording, List<Word> words, Placement placement, SourceSpan span)
                      implements DocumentElement {

    /**
     * Copies the word list so that the sentence stays the sentence it was built as.
     */
    public Sentence {
        words = List.copyOf(words);
    }

    @Override
    public List<Word> words() {
        return List.copyOf(this.words);
    }
}
