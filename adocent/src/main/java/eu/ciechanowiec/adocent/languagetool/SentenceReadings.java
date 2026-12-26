package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.inline.AnchorText;
import eu.ciechanowiec.adocent.document.wording.FormattingMarks;
import eu.ciechanowiec.adocent.document.wording.ReferenceNaming;
import eu.ciechanowiec.adocent.document.wording.SpanText;
import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.ParagraphLocation;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.ArrayList;
import java.util.List;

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
 * what the document supplies rather than asking for it a sentence at a time. The marks that render as
 * formatting are read over the whole stretch of prose a sentence stands in, because a pair of them may
 * open in one sentence of a paragraph and close in another.
 *
 * <p>A fourth reading is the wording with the author's own quotations kept in it, which the spelling
 * rule decides by. A quotation in AsciiDoc quotation marks is blanked from the wording view these
 * rules read, because the grammar of the sentence quoting it is not the grammar of the quotation, yet
 * a misspelling inside it is the author's unless a source the document cites holds the quotation.
 *
 * @param sources the sources as they were written
 * @param wording the author-written wording view of those sources, with its quotations left out
 * @param quoting the same view with the author's own quotations kept
 * @param anchors the words each place of the document supplies to a reference showing none of its own
 */
record SentenceReadings(SpanText sources, WordedSpan wording, WordedSpan quoting, AnchorText anchors) {

    private static final String BREAK = " ";

    /**
     * Reads the four readings off a parsed document.
     *
     * @param parsed the parsed document whose sentences are read
     * @return the readings of every sentence of the document
     */
    static SentenceReadings of(ParsedDocument parsed) {
        return new SentenceReadings(
            new SpanText(parsed.document().source()), WordedSpan.withoutQuotations(parsed), WordedSpan.quoting(parsed),
            AnchorText.of(parsed.document(), SectionName.NAME)
        );
    }

    SentenceReadings within(ParagraphLocation location) {
        return new SentenceReadings(
            this.sources().within(location.position(), location.lineCount()),
            this.wording().within(location), this.quoting().within(location), this.anchors()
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
     * Gives the sentence with everything that is not author-written wording blanked out, except the
     * author's own quotations.
     *
     * @param sentence the sentence to read
     * @return the wording of the sentence with its quotations kept, of the same length as its written text
     */
    String quoted(Sentence sentence) {
        return this.quoting().wording(sentence.span());
    }

    /**
     * Gives the sentence as a reader is shown it, and the carrying of an offset of it back.
     *
     * @param sentence the sentence to read
     * @return the reading of the sentence apart from the naming its references are written with
     */
    ReferenceNaming naming(Sentence sentence) {
        return this.namings(new CheckedProse(List.of(sentence))).getFirst();
    }

    /**
     * Gives every sentence of one stretch of prose as a reader is shown it.
     *
     * <p>The sentences are read as one text, joined by the single space a reader reads between
     * them, so that a pair of formatting marks opening in one sentence and closing in another is
     * read as the pair it is.
     *
     * @param prose the prose to read
     * @return the reading of each sentence of that prose, in the order the sentences are written
     */
    List<ReferenceNaming> namings(CheckedProse prose) {
        List<String> written = prose.sentences().stream().map(this::written).toList();
        FormattingMarks marks = FormattingMarks.of(String.join(BREAK, written));
        List<ReferenceNaming> namings = new ArrayList<>();
        int from = 0;
        for (String sentence : written) {
            namings.add(new ReferenceNaming(sentence, this.anchors(), true, marks.within(from, sentence.length())));
            from += sentence.length() + BREAK.length();
        }
        return List.copyOf(namings);
    }
}
