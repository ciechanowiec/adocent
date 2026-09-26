package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * A corpus of words no heading may open with, with what a rule says about a heading that does.
 *
 * <p>Both languages ban the same shape of heading and ban it with a list of words, so the walk over
 * the headings of a document lives here and each of the two rules is its corpus and its message and
 * nothing else. The expression is anchored at the wording of the heading rather than bounded on both
 * sides, because the defect is a heading that opens with such a word rather than one that carries it
 * anywhere.
 *
 * <p>One heading yields at most one finding, which is what the specification allows for one defect
 * at one source location, so the first word that matches is the one the rule reports.
 *
 * @param opener  the expression matching a heading that opens with a word of the corpus
 * @param message what the rule says, with the word it found filled into it
 */
public record HeadingOpening(Pattern opener, String message) {

    /**
     * Reads one corpus of opening words the JAR carries.
     *
     * @param corpus  the name of the corpus
     * @param regard  whether the words are matched with regard to their case
     * @param message what the rule says about a heading opening with one of them
     * @return the sweep, ready to read a document
     */
    public static HeadingOpening of(String corpus, WordingCase regard, String message) {
        return new HeadingOpening(opener(new WordingCorpus(corpus).entries(), regard), message);
    }

    /*
     * The expression is written here rather than beside the shapes the corpus itself gives, because
     * a heading is the only place a rule objects to where a word stands. The bound behind it is the
     * absence of a further word character, which keeps a corpus holding a word from objecting to a
     * longer word that begins with it.
     */
    private static Pattern opener(Collection<String> words, WordingCase regard) {
        return Pattern.compile(
            regard.flagged("^(?:%s)(?![\\p{L}\\p{N}_])".formatted(String.join("|", words)))
        );
    }

    /**
     * Finds every heading the corpus objects to.
     *
     * @param parsed the document to read
     * @return one finding for each heading that opens with a word of the corpus
     */
    public List<Finding> found(ParsedDocument parsed) {
        return new Wording(parsed).headings().stream()
            .map(this::on)
            .flatMap(Optional::stream)
            .toList();
    }

    private Optional<Finding> on(WordedHeading heading) {
        return this.opener()
            .matcher(heading.wording())
            .results()
            .findFirst()
            .map(match -> this.at(heading, match));
    }

    private Finding at(WordedHeading heading, MatchResult match) {
        int start = heading.column() + match.start();
        return heading.found(
            start,
            start + match.end() - match.start() - 1,
            this.message().formatted(heading.wording().substring(match.start(), match.end()))
        );
    }
}
