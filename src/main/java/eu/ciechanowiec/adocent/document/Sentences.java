package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Sentence;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The splitting of one stretch of body prose into the sentences it is made of.
 *
 * <p>The split follows the sentence boundaries of the document language, so an abbreviation ending
 * in a full stop does not become the end of a sentence. The boundaries are read by the segmenter the
 * embedded LanguageTool release carries rather than by the one the platform offers. The platform's
 * refuses to end a sentence before a lowercase word, which is what keeps an abbreviation whole, and
 * a sentence of an AsciiDoc document opens on a lowercase word whenever it opens on a macro. Such a
 * sentence would otherwise be measured as the tail of the sentence written before it.
 *
 * <p>A footnote macro attached after sentence punctuation is blanked before the segmenter reads the
 * prose. The blank view has the same length as the source, so the punctuation is followed by the
 * whitespace the segmenter needs and every resulting offset still addresses the original source.
 * The text and span of each sentence are read from that original source, which keeps the attached
 * footnotes in the preceding sentence's source span while leaving their punctuation out of boundary
 * detection.
 *
 * <p>Monospaced spans are blanked in that view as well. A full stop inside a span, as in
 * {@code `Structure.NumberingDepth`}, belongs to an identifier rather than ending a sentence, yet the
 * segmenter would end one there before the capital letter that follows it.
 *
 * <p>A boundary the segmenter reads inside a link or a cross-reference is passed over, because the
 * reference renders as one run of words. The words a link shows may end in a question mark followed
 * by the caret asking for a new window, and a sentence ending between the two would hand each half of
 * the link to the rules as though it were not a reference.
 *
 * <p>Every sentence is measured against the source text rather than the filled-in copy of it, which
 * is what keeps the span of a sentence pointing at the wording its author wrote.
 *
 * @param fragment   the stretch of sources holding the prose
 * @param attributes the attributes filled into the sentence text
 * @param language   the language whose segmenter reads the prose
 */
record Sentences(SourceFragment fragment, AttributeText attributes, Language language) {

    Sentences(SourceFragment fragment, ProseContext context) {
        this(fragment, context.attributes(), context.language());
    }

    /**
     * Splits the prose into sentences.
     *
     * @return the sentences, in the order they are written
     */
    List<Sentence> all() {
        String raw = this.fragment().raw();
        String segmented = new ReferenceCode(FootnoteMarkup.blanked(raw)).masked();
        boolean[] referenced = ReferenceNaming.interior(segmented);
        List<Sentence> found = new ArrayList<>();
        int start = 0;
        int cursor = 0;
        for (String piece : SentenceBoundaries.in(segmented, this.language())) {
            cursor += piece.length();
            int end = FootnoteMarkup.attachedEnd(raw, cursor);
            if (end > start && outside(raw, referenced, end)) {
                this.sentence(raw, start, end).ifPresent(found::add);
                start = end;
            }
        }
        return List.copyOf(found);
    }

    private static boolean outside(CharSequence raw, boolean[] referenced, int end) {
        return end >= raw.length() || !referenced[end];
    }

    private Optional<Sentence> sentence(String raw, int start, int end) {
        int opening = opening(raw, start, end);
        int closing = closing(raw, opening, end);
        if (opening >= closing) {
            return Optional.empty();
        }
        String text = this.attributes().filled(raw.substring(opening, closing));
        return Optional.of(new Sentence(text, this.fragment().spanOf(opening, closing)));
    }

    private static int opening(CharSequence raw, int start, int end) {
        int at = start;
        while (at < end && Character.isWhitespace(raw.charAt(at))) {
            at += 1;
        }
        return at;
    }

    private static int closing(CharSequence raw, int start, int end) {
        int at = end;
        while (at > start && Character.isWhitespace(raw.charAt(at - 1))) {
            at -= 1;
        }
        return at;
    }
}
