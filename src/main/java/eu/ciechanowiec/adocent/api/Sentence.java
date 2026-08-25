package eu.ciechanowiec.adocent.api;

import java.util.List;

/**
 * One sentence of body prose.
 *
 * <p>The text is the wording after attribute references have been filled in and after the line
 * breaks inside the sentence have been folded into single spaces, which is the sentence as a reader
 * meets it. The span, by contrast, covers the sentence as its author wrote it, so a finding about a
 * sentence points at the source rather than at the filled-in copy of it.
 *
 * @param text  the wording of the sentence
 * @param words the words of the sentence, in the order they are written
 * @param span  the place in the sources the sentence was written at
 */
public record Sentence(String text, List<String> words, SourceSpan span)
                      implements DocumentElement {

    /**
     * Copies the word list so that the sentence stays the sentence it was built as.
     */
    public Sentence {
        words = List.copyOf(words);
    }

    @Override
    public List<String> words() {
        return List.copyOf(this.words);
    }
}
