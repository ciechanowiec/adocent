package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.List;
import java.util.regex.Pattern;

/**
 * One corpus of wording the JAR carries, read as the expression a rule matches with.
 *
 * <p>The longest of these corpora runs to several hundred entries, which is why they are resources
 * rather than literals of a class. An entry is an expression rather than a plain word, because a
 * corpus writes its inflections as alternations, and reading them any other way would mean spelling
 * out several thousand entries by hand.
 *
 * <p>All the entries of a corpus are matched as one alternation rather than one at a time. A rule
 * therefore walks a line once however long its corpus is, and two entries that could both match at
 * one place yield the one finding that the specification allows for one defect at one location.
 *
 * <p>An entry is matched as a whole word in any alphabet, so a Polish word that begins or ends with a
 * letter carrying a diacritic is bounded like an English one. A corpus kept for both languages
 * carries the label of each language in its name, as {@code too-wordy-en} and {@code too-wordy-pl}
 * do.
 *
 * @param name the name of the corpus, which is the name of the resource the JAR carries it at
 */
record ProseCorpus(String name) {

    /**
     * The shape of an entry matched as a whole word.
     */
    static final String WHOLE = "(?<![\\p{L}\\p{N}_])(?:%s)(?![\\p{L}\\p{N}_])";

    /**
     * Matching without regard to case, in every alphabet.
     */
    static final int CASELESS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    /**
     * Reads a corpus as an expression matching any of its entries as a whole word.
     *
     * @param name the name of the corpus
     * @return the expression, matched without regard to case
     */
    static Pattern words(String name) {
        return shaped(WHOLE, name);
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
            shape.formatted(new ProseCorpus(name).joined()), CASELESS
        );
    }

    /**
     * Names the corpus a rule keeps for one language.
     *
     * @param name     the name the corpus has in every language
     * @param language the language of the document
     * @return the name of the corpus of that language
     */
    static String of(String name, Language language) {
        return "%s-%s".formatted(name, language.label());
    }

    /**
     * Reads a corpus as an expression matching any of its entries as a whole word, case for case.
     *
     * @param name the name of the corpus
     * @return the expression, matched with regard to case
     */
    static Pattern cased(String name) {
        return Pattern.compile("\\b(?:%s)\\b".formatted(new ProseCorpus(name).joined()));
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
