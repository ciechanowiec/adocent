package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * One corpus of wording the JAR carries, read as the expression a rule matches with.
 *
 * <p>The longest of these corpora runs to several hundred entries, which is why they are resources
 * rather than literals of a class. An entry is an expression rather than a plain word, because the
 * corpora were ported from a style that wrote its inflections as alternations, and reading them any
 * other way would have meant expanding several thousand entries by hand.
 *
 * <p>All the entries of a corpus are matched as one alternation rather than one at a time. A rule
 * therefore walks a line once however long its corpus is, and two entries that could both match at
 * one place yield the one finding that the specification allows for one defect at one location.
 *
 * @param name the name of the corpus, which is the name of the resource the JAR carries it at
 */
record ProseCorpus(String name) {

    /**
     * Reads a corpus as an expression matching any of its entries as a whole word.
     *
     * @param name the name of the corpus
     * @return the expression, matched without regard to case
     */
    static Pattern words(String name) {
        return shaped("\\b(?:%s)\\b", name);
    }

    /**
     * Reads a corpus as an expression matching any of its entries anywhere in a line.
     *
     * <p>A corpus is read this way when its entries carry their own boundaries or end in a character
     * that is not part of a word, because a word boundary around such an entry would never hold.
     *
     * @param name the name of the corpus
     * @return the expression, matched without regard to case
     */
    static Pattern anywhere(String name) {
        return shaped("(?:%s)", name);
    }

    /**
     * Reads a corpus into a shape of a rule's own.
     *
     * <p>A rule reads a corpus this way when the wording it objects to is the corpus standing in a
     * context, such as an absolute adjective that only becomes a defect once a degree modifier is
     * written in front of it.
     *
     * @param shape the expression the corpus is written into, which carries one {@code %s}
     * @param name  the name of the corpus
     * @return the expression, matched without regard to case
     */
    static Pattern shaped(String shape, String name) {
        return Pattern.compile(
            shape.formatted(new ProseCorpus(name).joined()), Pattern.CASE_INSENSITIVE
        );
    }

    /**
     * Reads a corpus as an expression matching any of its entries as a whole word, case for case.
     *
     * @param name the name of the corpus
     * @return the expression, matched with regard to case
     */
    static Pattern cased(String name) {
        return Pattern.compile(
            new ProseCorpus(name).entries()
                .stream()
                .map("\\b(?:%s)\\b"::formatted)
                .collect(Collectors.joining("|"))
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
    List<String> entries() {
        return new CarriedResource("/rule/prose/%s.txt".formatted(this.name())).text()
            .lines()
            .toList();
    }

    private String joined() {
        return String.join("|", this.entries());
    }
}
