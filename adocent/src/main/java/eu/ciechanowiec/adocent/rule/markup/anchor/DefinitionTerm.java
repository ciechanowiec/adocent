package eu.ciechanowiec.adocent.rule.markup.anchor;

import java.util.List;
import java.util.Locale;

/**
 * An explicit name introduced at an authored inline anchor, without an adequacy verdict.
 *
 * @param identifier      the exact declared anchor
 * @param name            the visible canonical name
 * @param passage         the native paragraph owning this definition occurrence
 * @param sentenceInitial whether the capital of the name may be the capital of the definition's sentence
 */
record DefinitionTerm(String identifier, String name, DefinitionPassage passage, boolean sentenceInitial) {

    /**
     * Settles the first letter of a name whose capital may be its sentence's by the uses of the name.
     *
     * <p>The case the uses inside sentences write more often is the case of the name. Lowercase wins a
     * tie, and with no such use, because a capital the document writes no more often than lowercase is
     * the sentence's.
     *
     * @param uses the name as written by its uses inside sentences
     * @return the definition with its settled name
     */
    DefinitionTerm settled(List<String> uses) {
        String lowered = lowered(this.name());
        long capitals = uses.stream().filter(this.name()::equals).count();
        long lowercase = uses.stream().filter(lowered::equals).count();
        String settled = this.sentenceInitial() && capitals <= lowercase ? lowered : this.name();
        return new DefinitionTerm(this.identifier(), settled, this.passage(), false);
    }

    private static String lowered(String written) {
        int first = written.codePointAt(0);
        return new String(Character.toChars(first)).toLowerCase(Locale.ROOT)
            + written.substring(Character.charCount(first));
    }
}
