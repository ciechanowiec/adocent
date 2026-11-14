package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every rule of the citation group.
 *
 * <p>The group is closed: the rules named here are the citation rules adocent has, and a run reads a
 * document with all of them or with the subset the configuration leaves enabled. No citation rule
 * reads a numeric setting. The bibliography format reads the configured section about the document,
 * because the bibliography stands directly before that section.
 */
@UtilityClass
public final class CitationChecks {

    /**
     * Gives every rule of the group.
     *
     * @param configuration the effective configuration of the run, which carries the fragments
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all(EffectiveConfiguration configuration) {
        return List.of(
            new CitationWording(),
            new BibliographyFormat(configuration),
            new ClosedSourceList(),
            new FootnoteFormat(),
            new InferencePrefix(),
            new Overreach(),
            new QuoteDelimiters(),
            new UnrenderedQuote()
        );
    }
}
