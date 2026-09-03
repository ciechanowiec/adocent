package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every rule of the prose group.
 *
 * <p>The group is closed: the rules named here are the prose rules adocent has, and a run reads a
 * document with all of them or with the subset the configuration leaves enabled. They are assembled
 * in five batches, one for wording that fills space, one for wording that names the wrong thing, one
 * for the voice a document speaks in, one for the mechanics of a sentence, and one for the rules that
 * read a sentence through a model, so that no one type has to name thirty-nine others. No prose rule reads a numeric
 * setting, so none of them is given the
 * configuration to read one from. The vocabulary is given to the group whole, because a rule reading
 * it reads the terms of the document rather than a value the configuration resolved.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
public record ProseChecks(Vocabulary vocabulary) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return Stream.of(
            new AntiFluffChecks().all(),
            new PrecisionChecks().all(),
            new VoiceChecks().all(),
            new MechanicsChecks(this.vocabulary()).all(),
            new AnalyzedChecks().all()
        )
            .flatMap(List::stream)
            .map(this::named)
            .toList();
    }

    private BuiltInCheck named(BuiltInCheck check) {
        return new NamedProse(check, this.vocabulary());
    }
}
