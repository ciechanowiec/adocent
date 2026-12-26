package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A stretch of wording no document may carry, with what a rule says about wording it found.
 *
 * <p>Most rules about words are exactly this: an expression and a sentence. Keeping the walk in one
 * place is what lets each of those rules be its expression, its message and nothing else, and what
 * makes every one of them report a match the same way, at the columns the wording was written at.
 * The rule gives the message when it reads a document, worded in the language of that document.
 *
 * @param pattern the expression matching the wording the rule objects to
 */
public record BannedWording(Pattern pattern) {

    /*
     * The vocabulary of a caller that declares no name, which every match stands outside of.
     */
    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    /**
     * Reads one corpus of banned wording the JAR carries.
     *
     * @param corpus the name of the corpus
     * @param regard whether the wording is matched with regard to its case
     * @return the sweep, ready to read a document
     */
    public static BannedWording of(String corpus, WordingCase regard) {
        return new BannedWording(WordingCorpus.anyOf(new WordingCorpus(corpus).entries(), regard));
    }

    /**
     * Finds every stretch of wording the rule objects to.
     *
     * @param parsed  the document to read
     * @param message what the rule says, with the wording it found filled into it
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> found(ParsedDocument parsed, String message) {
        return this.found(parsed, NOTHING, message);
    }

    /**
     * Finds every stretch of wording the rule objects to outside the names a vocabulary declares.
     *
     * <p>A name is written the way its owner writes it, so wording lying wholly inside an exact
     * declared name was not chosen by the author of the document and cannot be repaired there. The
     * same wording written anywhere else is matched as it always was, which is what keeps the
     * exemption to the name rather than to the word the name happens to contain.
     *
     * @param parsed   the document to read
     * @param declared the vocabulary whose exact multiword names the rule passes over
     * @param message  what the rule says, with the wording it found filled into it
     * @return one finding for each match outside those names, at the columns the match covers
     */
    public List<Finding> found(ParsedDocument parsed, Vocabulary declared, String message) {
        return new Wording(parsed).lines().stream().flatMap(line -> this.on(line, declared, message)).toList();
    }

    /**
     * Finds every stretch of wording the rule objects to outside the names a vocabulary declares,
     * each with the wording that repairs it.
     *
     * <p>The message is filled in with the wording found and then with its repair, and the repair is
     * offered as the replacement of the finding.
     *
     * @param parsed   the document to read
     * @param declared the vocabulary whose exact multiword names the rule passes over
     * @param message  what the rule says, with the wording found and then its repair filled into it
     * @param repair   the wording that replaces the wording found
     * @return one finding for each match outside those names, at the columns the match covers
     */
    public List<Finding> found(
        ParsedDocument parsed, Vocabulary declared, String message, UnaryOperator<String> repair
    ) {
        return new Wording(parsed).lines().stream().flatMap(
            line -> this.matches(line, declared).map(
                match -> repaired(line, match, message, repair.apply(line.matched(match)))
            )
        ).toList();
    }

    private static Finding repaired(WordedLine line, MatchResult match, String message, String repaired) {
        return line.found(match, message.formatted(line.matched(match), repaired), repaired);
    }

    private Stream<MatchResult> matches(WordedLine line, Vocabulary declared) {
        return this.pattern()
            .matcher(line.wording())
            .results()
            .filter(match -> declared.outsideName(line.wording(), match.start(), match.end()));
    }

    private Stream<Finding> on(WordedLine line, Vocabulary declared, String message) {
        return this.matches(line, declared).map(match -> line.found(match, message.formatted(line.matched(match))));
    }
}
