package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects a hyphen after an adverb ending in ly.
 *
 * <p>An adverb ending in ly can modify only the word after it, so the hyphen resolves an ambiguity
 * that never arises. Dropping it removes a character and changes nothing a reader understands. Only a
 * word the dictionary reads as an adverb counts, so a month such as July opening a range stays apart.
 */
record LyHyphens() implements BuiltInCheck {

    private static final String HYPHENATED
        = "(?U)\\b([^\\s-]+ly)-\\w+\\b";

    private static final String ADVERB = "RB";

    private static final WordReadings READINGS = new WordReadings(Language.ENGLISH);

    private static final TokenSweep SWEEP = new TokenSweep(
        Pattern.compile(HYPHENATED),
        "'%s' hyphenates after an adverb ending in 'ly', which reads as one word already",
        (_, match) -> adverb(match.group(1))
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("LyHyphens");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }

    private static boolean adverb(String word) {
        return READINGS.of(word).stream().anyMatch(reading -> WordReadings.tagged(reading, ADVERB));
    }
}
