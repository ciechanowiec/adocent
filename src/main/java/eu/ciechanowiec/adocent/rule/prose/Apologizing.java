package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects an apology standing in for a stated gap.
 *
 * <p>An apology for what a document does not cover leaves the reader with neither the coverage nor a
 * description of what is missing. Naming the gap costs the same number of words and tells the
 * reader what to do next.
 */
record Apologizing() implements BuiltInCheck {

    private static final String MESSAGE = "Apology '%s' stands in for a stated gap";

    private static final TokenSweep ENGLISH = new TokenSweep(
        Pattern.compile("More research is needed", Pattern.CASE_INSENSITIVE), MESSAGE
    );

    private static final TokenSweep POLISH = new TokenSweep(
        Pattern.compile(
            "(?:potrzebne|konieczne|niezbędne) są (?:dalsze|dodatkowe) badania"
                + "|(?:wymaga|wymagają|potrzeba) (?:to )?(?:dalszych|dodatkowych) badań",
            ProseCorpus.CASELESS
        ),
        MESSAGE
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Apologizing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Bilingual<>(ENGLISH, POLISH).in(parsed).found(parsed);
    }
}
