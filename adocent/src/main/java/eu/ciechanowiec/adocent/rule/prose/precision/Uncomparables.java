package eu.ciechanowiec.adocent.rule.prose.precision;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;

/**
 * Rejects a degree modifier on an absolute adjective.
 *
 * <p>An absolute adjective names a state that a thing either is in or is not, so a degree modifier on
 * it asks the reader to imagine a scale that does not exist. Either the adjective holds, and the
 * modifier is noise, or a different adjective was meant.
 *
 * <p>The degree modifiers are bound to the whole list of absolute adjectives rather than to its
 * first entry, which is what makes every one of the adjectives carry the check. An expression of
 * modifiers joined to a bare list of adjectives would bind the modifier to the first of them
 * alone.
 */
public record Uncomparables() implements BuiltInCheck {

    /*
     * A number directly before more, alone or joined to it by or or and, makes more count the things
     * the adjective describes rather than grade the adjective, as in one or more singular nouns. The
     * number is bounded by any character other than a letter or digit rather than by a word boundary,
     * so the underscore opening an italic phrase such as _one or more singular nouns_ bounds it too.
     */
    private static final String COUNTED = "(?<!(?:^|[^\\p{L}\\p{N}])"
        + "(?:\\d{1,9}|one|two|three|four|five|six|seven|eight|nine|ten)\\s(?:(?:or|and)\\s)?)";

    private static final String ENGLISH
        = "\\b(?:absolutely|most|" + COUNTED + "more|less|least|very|quite|largely|extremely|increasingly"
            + "|kind of|mildy|hardly|greatly|sort of)\\s+(?:%s)\\b";

    /*
     * A Polish corpus holds the stems of absolute adjectives, so one entry reads the adjective in
     * every case and gender and the adverb built from it. A comparative formed on such a stem, as in
     * najoptymalniejszy, grades the adjective without a separate modifier.
     */
    private static final String POLISH
        = "(?<![\\p{L}\\p{N}_])(?:(?:bardzo|bardziej|najbardziej|mniej|najmniej|całkiem|dość|dosyć|nieco"
            + "|trochę|wysoce|niezwykle|absolutnie)\\s+(?:%1$s)(?:y|a|e|ego|ej|emu|ym|ymi|ych|ą|i|ie)"
            + "|(?:naj)?(?:%1$s)iejsz\\p{L}*)(?![\\p{L}\\p{N}_])";

    private static final TokenSweep IN_ENGLISH = new TokenSweep(
        ProseCorpus.shaped(ENGLISH, ProseCorpus.of("uncomparables", Language.ENGLISH)),
        WordingCatalog.carried().text(ProseMessage.UNCOMPARABLE, Language.ENGLISH)
    );

    private static final TokenSweep IN_POLISH = new TokenSweep(
        ProseCorpus.shaped(POLISH, ProseCorpus.of("uncomparables", Language.POLISH)),
        WordingCatalog.carried().text(ProseMessage.UNCOMPARABLE, Language.POLISH)
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Uncomparables");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Bilingual<>(IN_ENGLISH, IN_POLISH).in(parsed).found(parsed);
    }
}
