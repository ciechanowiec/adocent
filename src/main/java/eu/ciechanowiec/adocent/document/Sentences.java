package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Sentence;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The splitting of one stretch of body prose into the sentences it is made of.
 *
 * <p>The split follows the sentence boundaries of the document language, so an abbreviation ending
 * in a full stop does not become the end of a sentence. Every sentence is measured against the source
 * text rather than the filled-in copy of it, which is what keeps the span of a sentence pointing at
 * the wording its author wrote.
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
        BreakIterator boundaries = BreakIterator.getSentenceInstance(locale(this.language()));
        boundaries.setText(raw);
        List<Sentence> found = new ArrayList<>();
        int start = boundaries.first();
        for (int end = boundaries.next(); end != BreakIterator.DONE; end = boundaries.next()) {
            this.sentence(raw, start, end).ifPresent(found::add);
            start = end;
        }
        return List.copyOf(found);
    }

    private static Locale locale(Language language) {
        return Locale.forLanguageTag(language.label());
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
