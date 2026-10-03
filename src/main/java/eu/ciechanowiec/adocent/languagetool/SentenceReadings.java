package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.AnchorText;
import eu.ciechanowiec.adocent.document.ReferenceNaming;
import eu.ciechanowiec.adocent.document.SpanText;
import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.facts.ParagraphLocation;
import eu.ciechanowiec.adocent.facts.Sentence;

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
 * <p>A third reading is the sentence as a reader is shown it, which is the sentence as written with
 * the naming of every reference taken out of it and the words a reference showing none of its own
 * stands for read in its stead. Those words come from elsewhere in the document, so the reading holds
 * what the document supplies rather than asking for it a sentence at a time.
 *
 * @param sources the sources as they were written
 * @param wording the author-written wording view of those sources
 * @param anchors the words each place of the document supplies to a reference showing none of its own
 */
record SentenceReadings(SpanText sources, WordedSpan wording, AnchorText anchors) {

    SentenceReadings within(ParagraphLocation location) {
        return new SentenceReadings(
            this.sources().within(location.position(), location.lineCount()),
            this.wording().within(location), this.anchors()
        );
    }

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

    /**
     * Gives the sentence as a reader is shown it, and the carrying of an offset of it back.
     *
     * @param sentence the sentence to read
     * @return the reading of the sentence apart from the naming its references are written with
     */
    ReferenceNaming naming(Sentence sentence) {
        return new ReferenceNaming(this.written(sentence), this.anchors(), true);
    }
}
