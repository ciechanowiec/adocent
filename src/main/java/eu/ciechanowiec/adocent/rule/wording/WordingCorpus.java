package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One corpus of wording the JAR carries, read as the expression a rule matches with.
 *
 * <p>The longest of these corpora runs to a hundred entries, which is why they are resources rather
 * than literals of a class. An entry is an expression rather than a plain word, because a corpus
 * writes an inflection or a place name as one alternation and covers a family of wording with a
 * single entry.
 *
 * <p>The corpus is compiled into one expression rather than matched an entry at a time, so a line is
 * walked once however many entries the corpus holds. Every entry is bounded before the entries are
 * joined, so a corpus objects to a word rather than to the middle of a longer one, and so an entry
 * that is itself an alternation is bounded as a whole rather than at its first branch alone. The two
 * sides are bounded differently on purpose: the left one by a word boundary, which also holds in
 * front of an entry beginning with a punctuation mark, and the right one by the absence of a further
 * word character, which also holds behind an entry ending in a full stop.
 *
 * @param name the name of the corpus, which is the path of the resource the JAR carries it at
 */
public record WordingCorpus(String name) {

    /**
     * Reads a list of expressions as one expression matching any of them as a whole word.
     *
     * <p>A corpus that pairs the wording it objects to with the wording due in its place is matched
     * by the first side of each pair alone, which is why the expressions are passed in rather than
     * read from a corpus here.
     *
     * @param expressions the expressions to match, each already an expression rather than a word
     * @param regard      whether the wording is matched with regard to its case
     * @return the expression, matching whichever of them stands earliest in the wording
     */
    public static Pattern anyOf(Collection<String> expressions, WordingCase regard) {
        return Pattern.compile(
            regard.flagged(
                expressions.stream()
                    .map("\\b(?:%s)(?![\\p{L}\\p{N}_])"::formatted)
                    .collect(Collectors.joining("|"))
            )
        );
    }

    /**
     * Gives the entries of the corpus.
     *
     * <p>Every line of a corpus is an entry. A blank one would join the alternation as a branch
     * matching the empty string, which would object to every line of every document, so a test over
     * the corpora holds them to carrying no blank line rather than a check here dropping one.
     *
     * @return the entries, in the order the corpus writes them
     */
    public List<String> entries() {
        return new CarriedResource("/rule/%s.txt".formatted(this.name())).text().lines().toList();
    }
}
