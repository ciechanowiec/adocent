package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.document.SpanText;
import eu.ciechanowiec.adocent.document.WordedSpan;

/**
 * The two readings of one sentence a LanguageTool check is decided by.
 *
 * <p>A sentence is judged as it was written and kept as far as the author wrote wording, so the check
 * needs the sentence twice: once as the sources hold it, and once with everything that is not
 * author-written wording blanked out. Both are read off the same span by line and column, and blanking
 * replaces a character rather than removing it, so the two are the same length and an offset into the
 * one addresses the same place as that offset into the other.
 *
 * <p>The sentence is read off the sources rather than taken from the model, because the model fills
 * attribute references into the wording it carries and a filled-in reference is longer or shorter than
 * the reference it replaced. An offset into a filled-in sentence is no longer a column of the line it
 * was written on, and neither reading could be lined up against the other.
 *
 * @param sources the sources as they were written
 * @param wording the author-written wording view of those sources
 */
record SentenceReadings(SpanText sources, WordedSpan wording) {

    /**
     * Gives the sentence as the sources hold it.
     *
     * @param sentence the sentence to read
     * @return the written text of the sentence, with its line breaks folded to single spaces
     */
    String written(Sentence sentence) {
        return this.sources().of(sentence.span());
    }

    /**
     * Gives the sentence with everything that is not author-written wording blanked out.
     *
     * @param sentence the sentence to read
     * @return the wording of the sentence, of the same length as its written text
     */
    String worded(Sentence sentence) {
        return this.wording().wording(sentence.span());
    }
}
