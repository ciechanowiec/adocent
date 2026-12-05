package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * The structure rules about the section tree of a document and the headings that build it.
 *
 * @param configuration the effective configuration of the run
 * @param vocabulary    exact project names
 */
record HeadingChecks(EffectiveConfiguration configuration, Vocabulary vocabulary) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new SectionNesting(this.configuration()),
            new LoneSubsection(),
            new SiblingSections(this.configuration()),
            new SectionBodyLength(this.configuration()),
            new DominantSubsection(this.configuration()),
            new HeadingLength(this.configuration()),
            new HeadingPunctuation(this.vocabulary()),
            new HeadingNumber(),
            new DeclarativeHeading(this.vocabulary()),
            new DuplicateHeading(),
            new OpeningAbstract()
        );
    }
}
