package eu.ciechanowiec.adocent.rule.prose.voice;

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
import java.util.regex.Pattern;

/**
 * Rejects an apology standing in for a stated gap.
 *
 * <p>An apology for what a document does not cover leaves the reader with neither the coverage nor a
 * description of what is missing. Naming the gap costs the same number of words and tells the
 * reader what to do next.
 */
public record Apologizing() implements BuiltInCheck {

    private static final TokenSweep ENGLISH = new TokenSweep(
        Pattern.compile("More research is needed", Pattern.CASE_INSENSITIVE), said(Language.ENGLISH)
    );

    private static final TokenSweep POLISH = new TokenSweep(
        Pattern.compile(
            ProseCorpus.CASELESS + "(?:potrzebne|konieczne|niezbędne) są (?:dalsze|dodatkowe) badania"
                + "|(?:wymaga|wymagają|potrzeba) (?:to )?(?:dalszych|dodatkowych) badań"
        ),
        said(Language.POLISH)
    );

    @Override
    public RuleId id() {
        return ProseReading.rule("Apologizing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Bilingual<>(ENGLISH, POLISH).in(parsed).found(parsed);
    }

    private static String said(Language language) {
        return WordingCatalog.carried().text(ProseMessage.APOLOGY, language);
    }
}
