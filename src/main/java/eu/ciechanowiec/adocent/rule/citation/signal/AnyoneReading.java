package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.document.prose.SentenceBoundaries;
import eu.ciechanowiec.adocent.facts.Language;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Affirmative English ability statements whose person scope means each person.
 *
 * <p>Sentence boundaries keep a question or condition from borrowing a later assertion's modal.
 * Each quoted item is read independently by the citation comparison, so separate excerpts cannot
 * assemble a grammatical form that neither excerpt contains.
 *
 * @param text     the authored wording or one verbatim quotation
 * @param language the language whose person expressions are read
 */
record AnyoneReading(CharSequence text, Language language) {

    private static final Pattern PERSON = Pattern.compile(
        "(?iuU)(?<![\\p{L}\\p{M}\\p{N}_])(?:anyone|anybody)(?![\\p{L}\\p{M}\\p{N}_])"
    );

    Stream<SignalMatch> matches() {
        if (this.language() != Language.ENGLISH || !PERSON.matcher(this.text()).find()) {
            return Stream.empty();
        }
        List<SignalMatch> found = new ArrayList<>();
        int offset = 0;
        for (String sentence : SentenceBoundaries.in(this.text().toString(), this.language())) {
            signal(sentence, offset).ifPresent(found::add);
            offset += sentence.length();
        }
        return found.stream();
    }

    private static Optional<SignalMatch> signal(String sentence, int start) {
        return new AnyoneSentence(sentence).signal().map(
            signal -> new SignalMatch(signal.name(), start + signal.offset(), signal.length())
        );
    }
}
