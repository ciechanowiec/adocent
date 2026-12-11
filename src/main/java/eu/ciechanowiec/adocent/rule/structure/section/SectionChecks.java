package eu.ciechanowiec.adocent.rule.structure.section;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * The structure rules about the section tree of a document: how its sections nest and how much each
 * of them holds.
 *
 * @param configuration the effective configuration of the run
 */
public record SectionChecks(EffectiveConfiguration configuration) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new SectionNesting(this.configuration()),
            new LoneSubsection(),
            new SiblingSections(this.configuration()),
            new SectionBodyLength(this.configuration()),
            new DominantSubsection(this.configuration())
        );
    }
}
