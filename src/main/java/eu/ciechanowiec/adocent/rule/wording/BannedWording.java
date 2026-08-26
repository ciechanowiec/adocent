package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A stretch of wording no document may carry, with what a rule says about wording it found.
 *
 * <p>Most rules about words are exactly this: an expression and a sentence. Keeping the walk in one
 * place is what lets each of those rules be its expression, its message and nothing else, and what
 * makes every one of them report a match the same way, at the columns the wording was written at.
 *
 * @param pattern the expression matching the wording the rule objects to
 * @param message what the rule says, with the wording it found filled into it
 */
public record BannedWording(Pattern pattern, String message) {

    /**
     * Reads one corpus of banned wording the JAR carries.
     *
     * @param corpus  the name of the corpus
     * @param regard  whether the wording is matched with regard to its case
     * @param message what the rule says about wording it found
     * @return the sweep, ready to read a document
     */
    public static BannedWording of(String corpus, WordingCase regard, String message) {
        return new BannedWording(
            WordingCorpus.anyOf(new WordingCorpus(corpus).entries(), regard), message
        );
    }

    /**
     * Finds every stretch of wording the rule objects to.
     *
     * @param document the document to read
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> found(Document document) {
        return new Wording(document).lines().stream().flatMap(this::on).toList();
    }

    private Stream<Finding> on(WordedLine line) {
        return this.pattern()
            .matcher(line.wording())
            .results()
            .map(match -> line.found(match, this.message().formatted(line.matched(match))));
    }
}
