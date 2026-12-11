package eu.ciechanowiec.adocent.rule.prose.voice;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import java.util.List;

/**
 * Rejects a compound pronoun standing in for a gender-neutral one.
 *
 * <p>A compound pronoun asks the reader to read two words as one and still names only two of the
 * possibilities. The singular they is shorter, is read without a pause, and leaves nobody out.
 *
 * <p>The three spellings are not wrapped in word boundaries, because no boundary holds in front of
 * the opening parenthesis of {@code (s)he}. Guarding the left side against a word character or a
 * slash instead lets all three spellings match while still keeping the wording out of the middle of
 * a path.
 */
record GenderedPronoun() implements BuiltInCheck {

    private static final String COMPOUND
        = "(?<![\\w/])(?:%s)\\b";

    private static final TokenSweep SWEEP = new TokenSweep(
        ProseCorpus.shaped(COMPOUND, "gendered-pronoun"),
        "Compound pronoun '%s' where a gender-neutral pronoun is due"
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("GenderedPronoun");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.found(parsed);
    }
}
