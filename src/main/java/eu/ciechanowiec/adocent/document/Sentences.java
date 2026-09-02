package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Sentence;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.languagetool.Languages;
import org.languagetool.tokenizers.SentenceTokenizer;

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
 * <p>Every sentence is measured against the source text rather than the filled-in copy of it, which
 * is what keeps the span of a sentence pointing at the wording its author wrote.
 *
 * @param fragment   the stretch of sources holding the prose
 * @param language   the language the document is written in
 * @param attributes the attributes to fill into each sentence
 */
record Sentences(SourceFragment fragment, Language language, AttributeText attributes) {

    /**
     * Splits the prose into sentences.
     *
     * @return the sentences, in the order they are written
     */
    List<Sentence> all() {
        String raw = this.fragment().raw();
        String segmented = FootnoteMarkup.blanked(raw);
        List<Sentence> found = new ArrayList<>();
        int start = 0;
        int cursor = 0;
        for (String piece : segmenter(this.language()).tokenize(segmented)) {
            cursor += piece.length();
            int end = FootnoteMarkup.attachedEnd(raw, cursor);
            if (end > start) {
                this.sentence(raw, start, end).ifPresent(found::add);
                start = end;
            }
        }
        return List.copyOf(found);
    }

    /*
     * The segmenter of a language is read off the pinned artifact and holds no state of the text it
     * last read, so asking for it once per stretch of prose costs nothing a run would notice.
     */
    private static SentenceTokenizer segmenter(Language language) {
        return Languages.getLanguageForShortCode(language.label()).getSentenceTokenizer();
    }

    private Optional<Sentence> sentence(String raw, int start, int end) {
        int opening = opening(raw, start, end);
        int closing = closing(raw, opening, end);
        if (opening >= closing) {
            return Optional.empty();
        }
        String text = this.attributes().filled(raw.substring(opening, closing));
        return Optional.of(new Sentence(text, words(text), this.fragment().spanOf(opening, closing)));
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

    private static List<String> words(String text) {
        return Arrays.stream(text.split("[^\\p{L}\\p{N}]+"))
            .filter(word -> !word.isEmpty())
            .toList();
    }
}
