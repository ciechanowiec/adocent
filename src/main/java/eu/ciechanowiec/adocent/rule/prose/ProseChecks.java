package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every rule of the prose group.
 *
 * <p>The group is closed: the rules named here are the prose rules adocent has, and a run reads a
 * document with all of them or with the subset the configuration leaves enabled. They are assembled
 * in four batches, one for wording that fills space, one for wording that names the wrong thing, one
 * for the voice a document speaks in, and one for the mechanics of a sentence, so that no one type
 * has to name thirty-six others. No prose rule reads a numeric setting, so none of them is given the
 * configuration to read one from.
 */
public record ProseChecks() {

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
            new MechanicsChecks().all()
        )
            .flatMap(List::stream)
            .toList();
    }
}
