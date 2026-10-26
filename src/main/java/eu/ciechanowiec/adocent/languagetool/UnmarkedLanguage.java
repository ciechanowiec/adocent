package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * A word of the other language written without a language mark.
 *
 * <p>The spelling rule of a language reads every word as a word of that language, so an English
 * word left unmarked in Polish prose is reported as a misspelling and given Polish look-alikes as
 * its corrections, and a Polish word in English prose the same way round. Such a word is spelled
 * right. What it lacks is the mark that tells the reader and the checks which language it is
 * written in, or a term of the language around it. When the dictionary of the other language
 * accepts the word the spelling rule objected to, the finding stays and names that repair, and the
 * look-alikes are dropped, since none of them is it.
 *
 * <p>The other dictionary also accepts many Latin words and British spellings, so its accepting a
 * word does not tell which language the word is written in. The repair therefore asks for the mark
 * of the word's own language, such as {@code [.lang-en]}, without asserting which one it is. When a
 * label naming a language stands right before the word, as {@code łac.} does in
 * {@code łac. rabies} or {@code German} in {@code German Kindergeld}, the repair names that
 * language and its mark, such as {@code [.lang-la]}, whichever dictionary accepts the word.
 *
 * <p>Only a word written in lowercase, or with a capital first letter, and holding a vowel is read
 * this way. A single letter, and a unit symbol away from a number, keep the objection as a
 * misspelling. An acronym, and a unit symbol after a number, are no misspelling at all, as {@link
 * AcronymWord} and {@link UnitSymbol} describe.
 *
 * <p>A word both dictionaries accept is never objected to, so it never reaches this reading. A stem
 * of one language given an ending of the other is accepted by neither dictionary and keeps its
 * objection as a misspelling, because a mark cannot wrap half a word.
 */
@UtilityClass
final class UnmarkedLanguage {

    /*
     * A word of at least two letters with every letter after the first in lowercase. An acronym, a
     * single letter labelling a point, and a symbol such as a unit are found in both dictionaries
     * as abbreviations, and no language mark is what they lack.
     */
    private static final Pattern WORD = Pattern.compile("\\p{L}\\p{Ll}+(?:['\\x{2019}-]\\p{L}?\\p{Ll}+)*");

    private static final List<Label> LABELS = List.of(
        Label.of("Latin", "la", "łac.", "łacińskie", "lat.", "Latin"),
        Label.of("German", "de", "niem.", "niemieckie", "German"),
        Label.of("French", "fr", "fr.", "franc.", "francuskie", "French"),
        Label.of("English", "en", "ang.", "angielskie", "English"),
        Label.of("Polish", "pl", "pol.", "polskie", "Polish")
    );

    private static final Pattern VOWEL = Pattern.compile(
        "[aeiouyąęó]", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    /*
     * Each spelling rule named with the language whose dictionary is asked about the words it
     * objects to.
     */
    private static final Map<String, Language> OTHER = Map.of(
        "MORFOLOGIK_RULE_EN_US", Language.POLISH, "MORFOLOGIK_RULE_PL_PL", Language.ENGLISH
    );

    /**
     * Says what a spelling objection to a word of another language asks the author to do.
     *
     * @param before the wording before the word, as the author wrote it
     * @param word   the word the match covers, as the author wrote it
     * @param match  the LanguageTool match to judge
     * @return the message replacing the objection as a misspelling, or nothing when the match is no
     *         spelling objection, or no label names the word's language and the other language's
     *         dictionary does not accept the word
     */
    static Optional<String> message(String before, String word, RuleMatch match) {
        return Optional.ofNullable(OTHER.get(match.getRule().getId()))
            .filter(_ -> WORD.matcher(word).matches() && VOWEL.matcher(word).find())
            .flatMap(other -> labelled(before, other).or(() -> foreign(word, other)));
    }

    private static Optional<String> labelled(String before, Language other) {
        String term = other == Language.ENGLISH ? "a Polish term" : "an English term";
        return LABELS.stream().filter(label -> !label.code().equals(own(other)))
            .filter(label -> label.written().matcher(before).find()).findFirst()
            .map(label -> "Mark this %s word with [.lang-%s] or use %s.".formatted(label.name(), label.code(), term));
    }

    private static Optional<String> foreign(String word, Language other) {
        return Optional.of(other)
            .filter(language -> LanguageToolEngines.warmedWith(language, engine -> accepted(engine, word)))
            .map(UnmarkedLanguage::said);
    }

    /**
     * Says whether the dictionary of the other language accepts a word the spelling rule objected to.
     *
     * @param word  the word the match covers, as the author wrote it
     * @param match the spelling objection to the word
     * @return whether the match comes from a spelling rule and the other language's dictionary
     *         accepts the word
     */
    static boolean otherAccepts(String word, RuleMatch match) {
        return Optional.ofNullable(OTHER.get(match.getRule().getId()))
            .filter(other -> LanguageToolEngines.warmedWith(other, engine -> accepted(engine, word)))
            .isPresent();
    }

    private static String own(Language other) {
        return other == Language.ENGLISH ? "pl" : "en";
    }

    private static boolean accepted(JLanguageTool engine, String word) {
        SpellingCheckRule speller = engine.getAllRules().stream()
            .filter(SpellingCheckRule.class::isInstance)
            .map(SpellingCheckRule.class::cast)
            .findFirst()
            .orElseThrow(() -> new FailedRunException("LanguageTool carries no spelling rule for " + word));
        try {
            return !speller.isMisspelled(word);
        } catch (IOException exception) {
            throw new FailedRunException("LanguageTool cannot check the spelling of " + word, exception);
        }
    }

    private static String said(Language other) {
        return other == Language.ENGLISH
            ? "Mark this foreign word with its language, such as [.lang-en], or use a Polish term."
            : "Mark this foreign word with its language, such as [.lang-pl], or use an English term.";
    }

    /*
     * A label naming the language of the word right after it, as in łac. rabies or German Kindergeld.
     * Only marks and spaces may stand between the label and the word.
     */
    private record Label(String name, String code, Pattern written) {

        private static Label of(String name, String code, String... labels) {
            String alternatives = String.join("|", Stream.of(labels).map(Pattern::quote).toList());
            return new Label(
                name, code, Pattern.compile(
                    "(?<!\\p{L})(?:" + alternatives + ")[^\\p{L}\\p{N}]*$",
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
                )
            );
        }
    }
}
