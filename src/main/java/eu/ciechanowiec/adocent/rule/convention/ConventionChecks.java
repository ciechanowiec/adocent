package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every rule of the convention group.
 *
 * <p>The group is closed: the rules named here are the convention rules adocent has, and a run reads
 * a document with all of them or with the subset the configuration leaves enabled. They are
 * assembled in three batches, one for the rules that read a date or a time of day, one for the
 * rules that read how a quantity is notated and one for the rules that read how a sentence is
 * notated, so that no one type has to name the whole group. No convention rule reads a numeric setting, so none of them
 * is given the configuration to
 * read one from.
 *
 * @param vocabulary the exact names whose date strings are preserved
 */
public record ConventionChecks(Vocabulary vocabulary) {

    private static final String GROUP = "Convention";

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return Stream.of(
            new DateChecks(this.vocabulary()).all(), NumberChecks.all(this.vocabulary()),
            NotationChecks.all(this.vocabulary())
        ).flatMap(List::stream)
            .toList();
    }

    /**
     * Names one rule of the convention group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }
}
