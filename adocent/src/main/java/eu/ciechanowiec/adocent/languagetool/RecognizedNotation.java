package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.notation.AnonymizedNames;
import eu.ciechanowiec.adocent.notation.LegalIdentifiers;
import org.languagetool.rules.RuleMatch;

/**
 * Recognized identifiers and anonymized names keep their notation in both document languages.
 *
 * <p>A repertory symbol such as {@code P} in {@code P 14/10}, an issuer abbreviation such as {@code Pom.}
 * in {@code Dz. Urz. Woj. Pom. z 2018 r. poz. 102}, the letters {@code WE} in {@code 95/46/WE} and the
 * numbers of a file mark such as {@code DKN.5131.17.2024} are no words. The engine reads them as an
 * abbreviation missing its period, a sentence end, the preposition {@code we} or an impossible date. A
 * match that begins inside a recognized identifier, as {@link LegalIdentifiers} describes, is therefore
 * left out, whatever the rule. So is a match that begins inside the anonymization marker {@code (...)},
 * which stands for a name or an address rather than for an omission from a quotation. The Polish rules
 * judge the notation of signatures and journal addresses.
 *
 * <p>The period of an initial, as in {@code Gmina Ł. z 2020 r.}, ends no sentence when a lowercase word
 * follows it, so the objection that this word opens a sentence lowercase is left out. A one-letter word
 * before an initial of the same letter, as in {@code w W.}, repeats no word, so that objection is left out
 * too.
 *
 * @param written the sentence before language-engine projection
 */
record RecognizedNotation(String written) {

    private static final String SENTENCE_START = "UPPERCASE_SENTENCE_START";

    private static final String WORD_REPEAT = "WORD_REPEAT_RULE";

    boolean keeps(RuleMatch match) {
        int from = match.getFromPos();
        AnonymizedNames names = new AnonymizedNames(this.written());
        boolean identifier = new LegalIdentifiers(this.written()).holds(from, from + 1) || names.marks(from, from + 1);
        return !identifier && !continued(names, match) && !repeated(names, match);
    }

    private static boolean continued(AnonymizedNames names, RuleMatch match) {
        return SENTENCE_START.equals(match.getRule().getId())
            && names.continuations().stream().anyMatch(run -> run.end() - 1 == match.getFromPos());
    }

    private static boolean repeated(AnonymizedNames names, RuleMatch match) {
        return WORD_REPEAT.equals(match.getRule().getId())
            && names.initials().stream().anyMatch(run -> run.start() == match.getToPos() - 1);
    }
}
