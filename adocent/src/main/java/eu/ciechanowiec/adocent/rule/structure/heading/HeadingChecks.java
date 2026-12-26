package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * The structure rules about the headings of a document and the abstract that opens it.
 *
 * @param configuration the effective configuration of the run
 * @param vocabulary    exact project names
 */
public record HeadingChecks(EffectiveConfiguration configuration, Vocabulary vocabulary) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new HeadingLength(this.configuration()),
            new HeadingPunctuation(this.vocabulary()),
            new HeadingNumber(),
            new DeclarativeHeading(this.vocabulary()),
            new DuplicateHeading(),
            new OpeningAbstract()
        );
    }
}
