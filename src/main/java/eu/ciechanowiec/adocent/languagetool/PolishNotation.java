package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.OptionalEnding;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.languagetool.rules.RuleMatch;

/**
 * A Polish sentence whose point references and alternative endings the grammar checker leaves alone.
 *
 * <p>Polish cites a point of an act by its designation and a closing parenthesis, as in
 * {@code art. 6 ust. 1 lit. f)} or {@code pkt 3)}. The parenthesis belongs to the designation and has
 * no mate, so the engine reads it as a stray bracket and the letter before it as a misspelled word.
 * A designation of one or two lowercase letters, or a number with an optional letter, is therefore
 * a reference when it follows {@code lit.}, {@code pkt}, {@code ppkt}, {@code ust.} or {@code art.}
 * with its number, and a match lying within it is left out. Nothing else is a reference, so a label
 * typed at the start of a paragraph and a parenthesis that really is unpaired are reported.
 *
 * <p>The engine still reads the sentence as written rather than with the reference replaced. A
 * replacement would change what the words around the reference are read beside, and the engine would
 * object to punctuation the author placed correctly after the parenthesis.
 *
 * <p>An alternative ending in parentheses, as in {@code pracowałeś(-aś)}, is objected to by the
 * convention check on optional endings. What the engine says about the word with that ending, that
 * the ending is misspelled or wants a space before it, is a second and less exact objection to the
 * same thing, so it is left out. A misspelling of the word alone, reaching no part of the
 * parenthesis, is kept.
 *
 * @param text       the sentence as a reader is shown it
 * @param references the point references, each with its designation
 * @param endings    the words written with an alternative ending
 */
record PolishNotation(String text, List<MatchResult> references, List<MatchResult> endings) {

    private static final Pattern REFERENCE = Pattern.compile(
        "(?<![\\p{L}\\p{N}_])(?:lit\\.|pkt|ppkt|ust\\.|art\\.\\s+\\d+\\p{Ll}?)\\s+"
            + "((?:\\p{Ll}{1,2}|\\d+\\p{Ll}?)\\))"
    );

    private static final int DESIGNATION = 1;

    /**
     * Copies the recognized occurrences for the lifetime of this sentence.
     */
    PolishNotation {
        references = List.copyOf(references);
        endings = List.copyOf(endings);
    }

    /**
     * Reads one sentence of a document in the given language.
     *
     * @param text     the sentence as a reader is shown it
     * @param language the language of the document
     * @return the sentence with its Polish notation recognized, or with none in English
     */
    static PolishNotation of(String text, Language language) {
        if (language != Language.POLISH) {
            return new PolishNotation(text, List.of(), List.of());
        }
        return new PolishNotation(
            text, REFERENCE.matcher(text).results().toList(), OptionalEnding.polish(text)
        );
    }

    /**
     * Gives the sentence without the parenthesis that closes each point reference.
     *
     * @return the sentence whose remaining brackets are the ones that should pair
     */
    String paired() {
        StringBuilder paired = new StringBuilder(this.text());
        this.references().reversed().forEach(reference -> paired.deleteCharAt(reference.end(DESIGNATION) - 1));
        return paired.toString();
    }

    /**
     * Keeps every match except one lying within a designation or objecting to an ending.
     *
     * @param match the upstream finding, measured in the sentence as written
     * @return whether the finding concerns wording this notation leaves to the author
     */
    boolean keeps(RuleMatch match) {
        boolean referenced = this.references().stream().anyMatch(
            reference -> reference.start(DESIGNATION) <= match.getFromPos()
                && match.getToPos() <= reference.end(DESIGNATION)
        );
        boolean ended = this.endings().stream().anyMatch(
            ending -> ending.start() <= match.getFromPos() && match.getToPos() <= ending.end()
                && match.getToPos() > ending.start(OptionalEnding.ENDING)
        );
        return !referenced && !ended;
    }
}
