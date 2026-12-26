package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.DeclaredVocabulary;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;

/**
 * Every rule of the terminology group.
 *
 * <p>The group is closed: the rules named here are the terminology rules adocent has, and a run
 * reads a document with all of them or with the subset the configuration leaves enabled. The acronym rule receives the
 * configured section policy. The vocabulary is given to the group whole, because a rule reading it reads the terms of
 * the
 * document rather than a value the configuration resolved.
 *
 * @param vocabulary          the vocabulary the document declares its own terms in
 * @param expandInEachSection whether acronym expansions repeat in each section
 */
public record TerminologyChecks(Vocabulary vocabulary, boolean expandInEachSection) {

    private static final String GROUP = "Terminology";

    /**
     * Keeps spelling vocabulary separate from the terms the project declares familiar.
     *
     * @param repository          the project whose declared terms the group reads
     * @param expandInEachSection whether generic acronym expansions repeat by section
     */
    public TerminologyChecks(ProjectRepository repository, boolean expandInEachSection) {
        this(new DeclaredVocabulary(repository).declared(), expandInEachSection);
    }

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new Abbreviations(this.vocabulary()),
            new Acronyms(this.vocabulary(), this.expandInEachSection()),
            new WordList(this.vocabulary()),
            new Diacritical(),
            new DenizenLabels(),
            new AnimalLabels(),
            new GroupTerms(),
            new RasSyndrome(),
            new TermForm(this.vocabulary())
        );
    }

    /**
     * Names one rule of the terminology group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }
}
