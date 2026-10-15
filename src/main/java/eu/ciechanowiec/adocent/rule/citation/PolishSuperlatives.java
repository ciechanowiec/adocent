package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.text.Normalizer;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.languagetool.AnalyzedToken;

/**
 * Dictionary review of Polish superlative candidates beginning with naj.
 *
 * <p>A known word needs a superlative adjective or adverb reading. An unknown word retains the
 * former conservative signal, so an incomplete dictionary cannot silently approve its scope.
 *
 * @param text the source wording whose candidate spans are preserved
 */
record PolishSuperlatives(CharSequence text) {

    private static final Pattern CANDIDATES = Pattern.compile("(?iuU)\\bnaj[\\p{L}\\p{M}]*(?![\\p{L}\\p{M}\\p{N}_])");

    Stream<SignalMatch> matches() {
        return CANDIDATES.matcher(this.text()).results().filter(match -> possible(match.group()))
            .map(match -> new SignalMatch("naj", match.start(), match.end() - match.start()));
    }

    private static boolean possible(String word) {
        List<AnalyzedToken> readings = new WordReadings(Language.POLISH).of(
            Normalizer.normalize(word, Normalizer.Form.NFC)
        );
        return readings.isEmpty() || readings.stream().anyMatch(PolishSuperlatives::superlative);
    }

    private static boolean superlative(AnalyzedToken reading) {
        boolean degreeBearing = WordReadings.tagged(reading, "adj:") || WordReadings.tagged(reading, "adv:");
        return degreeBearing && Optional.ofNullable(reading.getPOSTag()).filter(tag -> tag.endsWith(":sup"))
            .isPresent();
    }
}
