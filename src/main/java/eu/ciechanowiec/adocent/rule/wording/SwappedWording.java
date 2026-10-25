package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.document.FormattingMarks;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A corpus of wording no document may carry, each entry with the wording due in its place.
 *
 * <p>The corpus is compiled into one expression rather than matched an entry at a time, so a line is
 * walked once however many entries the corpus holds, and two entries that could both match at one
 * place yield the one finding the specification allows for one defect at one location. Which entry
 * matched is settled afterwards by asking the entries which of them the found wording is, so the
 * expression carries no group per entry and stays within what a compiled expression may hold.
 *
 * <p>The message names both the wording found and the wording due, because for these rules the
 * repair is a word rather than a rewrite. A rule may say something else where an entry offers several
 * alternatives, each named on its own, so that a reader sees choices rather than one long phrase.
 *
 * @param pattern the expression matching any entry of the corpus
 * @param swaps   the entries, each able to recognize itself and to name the wording due
 * @param message what the rule says, with the wording found and the wording due filled into it
 * @param choices what the rule says where the wording due offers alternatives, with the wording found
 *                and the quoted alternatives filled into it, or nothing to say the message there too
 */
public record SwappedWording(Pattern pattern, List<WordSwap> swaps, String message, Optional<String> choices) {

    private static final Pattern SWAP = Pattern.compile("(?<!\\(\\?)(?<!\\(\\?<)=");

    private static final int SIDES = 2;

    private static final String ALTERNATIVE = " or ";

    /**
     * Copies the entries so that the corpus stays the corpus the rule declared.
     */
    public SwappedWording {
        swaps = List.copyOf(swaps);
    }

    /**
     * Builds a sweep that says the same message whatever the wording due offers.
     *
     * @param pattern the expression matching any entry of the corpus
     * @param swaps   the entries, each able to recognize itself and to name the wording due
     * @param message what the rule says, with the wording found and the wording due filled into it
     */
    public SwappedWording(Pattern pattern, List<WordSwap> swaps, String message) {
        this(pattern, swaps, message, Optional.empty());
    }

    /**
     * Reads one corpus of swaps the JAR carries.
     *
     * @param corpus  the name of the corpus
     * @param regard  whether the wording is matched with regard to its case
     * @param message what the rule says about wording it found
     * @return the sweep, ready to read a document
     */
    public static SwappedWording of(String corpus, WordingCase regard, String message) {
        return of(corpus, regard, message, Optional.empty());
    }

    /**
     * Reads one corpus of swaps the JAR carries, saying something else where an entry offers choices.
     *
     * @param corpus  the name of the corpus
     * @param regard  whether the wording is matched with regard to its case
     * @param message what the rule says about wording it found
     * @param choices what the rule says where the wording due offers alternatives
     * @return the sweep, ready to read a document
     */
    public static SwappedWording of(String corpus, WordingCase regard, String message, String choices) {
        return of(corpus, regard, message, Optional.of(choices));
    }

    private static SwappedWording of(String corpus, WordingCase regard, String message, Optional<String> choices) {
        List<String> entries = new WordingCorpus(corpus).entries();
        return new SwappedWording(
            WordingCorpus.anyOf(entries.stream().map(SwappedWording::sought).toList(), regard),
            entries.stream().map(entry -> swap(entry, regard)).toList(),
            message,
            choices
        );
    }

    /**
     * Finds every stretch of wording the corpus objects to.
     *
     * @param parsed the document to read
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> found(ParsedDocument parsed) {
        return new Wording(parsed).lines().stream().flatMap(this::on).toList();
    }

    @Override
    public List<WordSwap> swaps() {
        return List.copyOf(this.swaps);
    }

    /*
     * The marks of italics, bold and highlight are read as spaces, so an entry is recognized however
     * the word it objects to is emphasized, and the columns it is reported at stay the written ones.
     */
    private Stream<Finding> on(WordedLine line) {
        String plain = FormattingMarks.unemphasized(line.wording());
        return this.pattern()
            .matcher(plain)
            .results()
            .filter(match -> this.swap(plain, match).outsideReplacement(plain, match.start(), match.end()))
            .map(match -> line.found(match, this.said(line, plain, match)));
    }

    private String said(WordedLine line, String plain, MatchResult match) {
        String due = this.swap(plain, match).due();
        List<String> alternatives = List.of(due.split(ALTERNATIVE));
        return this.choices().filter(_ -> alternatives.size() > 1)
            .map(choice -> choice.formatted(line.matched(match), listed(alternatives)))
            .orElseGet(() -> this.message().formatted(line.matched(match), due));
    }

    /*
     * The alternatives are quoted one by one and joined as a list is in prose, with commas between
     * them and "or" before the last.
     */
    private static String listed(List<String> alternatives) {
        List<String> quoted = alternatives.stream().map("'%s'"::formatted).toList();
        return String.join(", ", quoted.subList(0, quoted.size() - 1)) + ALTERNATIVE + quoted.getLast();
    }

    private WordSwap swap(String plain, MatchResult match) {
        return this.swaps()
            .stream()
            .filter(swap -> swap.covers(plain, match.start(), match.end()))
            .findFirst()
            .orElseThrow(
                () -> new FailedRunException("No entry of the corpus is %s".formatted(match.group()))
            );
    }

    /*
     * An entry recognizes itself by being matched whole rather than by being anchored, so the
     * expression it is written as needs no wrapping of its own to keep an alternation together.
     */
    private static WordSwap swap(String entry, WordingCase regard) {
        return new WordSwap(
            Pattern.compile(regard.flagged(sought(entry))), SWAP.split(entry, SIDES)[1]
        );
    }

    /*
     * The wording an entry objects to stands in front of the first separator, and the wording due
     * in its place stands behind it, so a replacement that itself carries a separator stays whole.
     * The sign that opens a lookaround, such as the one that lets an entry object to a word only
     * before certain other words, belongs to the expression and separates nothing.
     */
    private static String sought(String entry) {
        return SWAP.split(entry, SIDES)[0];
    }
}
