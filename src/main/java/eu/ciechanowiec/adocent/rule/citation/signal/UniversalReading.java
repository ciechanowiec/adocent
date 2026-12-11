package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Universal words with shared meanings and unchanged source coordinates.
 *
 * @param text     the claim or quotation wording
 * @param language the language whose universal forms are read
 */
record UniversalReading(CharSequence text, Language language) {

    private static final Pattern WORDS = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_])\\p{L}[\\p{L}\\p{M}]*(?![\\p{L}\\p{M}\\p{N}_])"
    );

    Stream<SignalMatch> matches() {
        UniversalLexicon lexicon = new UniversalLexicon(this.language());
        AbsenceContext context = new AbsenceContext(this.text().toString());
        Stream<SignalMatch> words = WORDS.matcher(this.text()).results().flatMap(
            match -> lexicon.identity(match.group()).stream()
                .map(identity -> new SignalMatch(identity, match.start(), match.end() - match.start()))
        ).filter(context::keeps);
        return Stream.concat(words, new AnyoneReading(this.text(), this.language()).matches());
    }
}
