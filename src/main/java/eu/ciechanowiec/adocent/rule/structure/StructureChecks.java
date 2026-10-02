package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every rule of the structure group.
 *
 * <p>The group is closed: the rules named here are the structure rules adocent has, and a run reads
 * a document with all of them or with the subset the configuration leaves enabled. They are
 * assembled in three batches, one for the section tree, one for lists, and one for what the
 * configuration file settles, so that no one type has to name nineteen others.
 *
 * @param configuration the effective configuration of the run
 * @param vocabulary    the spellings whose capitalization belongs to the document
 */
public record StructureChecks(EffectiveConfiguration configuration, Vocabulary vocabulary) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return Stream.of(
            new HeadingChecks(this.configuration(), this.vocabulary()).all(),
            new ListChecks(this.vocabulary()).all(),
            new FragmentChecks(this.configuration()).all()
        )
            .flatMap(List::stream)
            .toList();
    }
}
