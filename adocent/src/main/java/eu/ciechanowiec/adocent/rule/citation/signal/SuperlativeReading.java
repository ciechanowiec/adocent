package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Superlative meanings with the original word boundaries and diagnostic positions.
 *
 * @param text     the authored wording or verbatim quotation
 * @param language the language whose superlative forms are read
 */
record SuperlativeReading(CharSequence text, Language language) {

    private static final Pattern WORDS = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_])\\p{L}[\\p{L}\\p{M}]*(?![\\p{L}\\p{M}\\p{N}_])"
    );

    Stream<SignalMatch> matches() {
        SuperlativeLexicon lexicon = new SuperlativeLexicon(this.language());
        return WORDS.matcher(this.text()).results().flatMap(
            match -> lexicon.identity(match.group()).stream()
                .map(identity -> new SignalMatch(identity, match.start(), match.end() - match.start()))
        );
    }
}
