package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.document.wording.FormattingMarks;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.lexicon.LexicalReplacement;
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
 * alternatives, each named on its own, so that a reader sees choices rather than one long phrase. The
 * rule gives both when it reads a document, worded in the language of that document.
 *
 * @param pattern the expression matching any entry of the corpus
 * @param swaps   the entries, each able to recognize itself and to name the wording due
 */
public record SwappedWording(Pattern pattern, List<WordSwap> swaps) {

    private static final String ALTERNATIVE = " or ";

    /**
     * Copies the entries so that the corpus stays the corpus the rule declared.
     */
    public SwappedWording {
        swaps = List.copyOf(swaps);
    }

    /**
     * Reads one corpus of swaps the JAR carries.
     *
     * @param corpus the name of the corpus
     * @param regard whether the wording is matched with regard to its case
     * @return the sweep, ready to read a document
     */
    public static SwappedWording of(String corpus, WordingCase regard) {
        List<LexicalReplacement> entries = new LexicalCorpus(corpus).replacements();
        return new SwappedWording(
            WordingCorpus.anyOf(entries.stream().map(LexicalReplacement::pattern).toList(), regard),
            entries.stream().map(entry -> swap(entry, regard)).toList()
        );
    }

    /**
     * Finds every stretch of wording the corpus objects to.
     *
     * @param parsed  the document to read
     * @param message what the rule says, with the wording found and the wording due filled into it
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> found(ParsedDocument parsed, String message) {
        return this.found(parsed, message, Optional.empty());
    }

    /**
     * Finds every stretch of wording the corpus objects to, saying something else where an entry offers
     * choices.
     *
     * @param parsed  the document to read
     * @param message what the rule says, with the wording found and the wording due filled into it
     * @param choices what the rule says where the wording due offers alternatives, with the wording found
     *                and the quoted alternatives filled into it
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> found(ParsedDocument parsed, String message, String choices) {
        return this.found(parsed, message, Optional.of(choices));
    }

    private List<Finding> found(ParsedDocument parsed, String message, Optional<String> choices) {
        return new Wording(parsed).lines().stream().flatMap(line -> this.on(line, message, choices)).toList();
    }

    @Override
    public List<WordSwap> swaps() {
        return List.copyOf(this.swaps);
    }

    /*
     * The marks of italics, bold and highlight are read as spaces, so an entry is recognized however
     * the word it objects to is emphasized, and the columns it is reported at stay the written ones.
     */
    private Stream<Finding> on(WordedLine line, String message, Optional<String> choices) {
        String plain = FormattingMarks.unemphasized(line.wording());
        return this.pattern()
            .matcher(plain)
            .results()
            .filter(match -> this.swap(plain, match).outsideReplacement(plain, match.start(), match.end()))
            .map(match -> line.found(match, said(line.matched(match), this.swap(plain, match), message, choices)));
    }

    private static String said(String found, WordSwap swap, String message, Optional<String> choices) {
        List<String> alternatives = List.of(swap.due().split(ALTERNATIVE));
        return choices.filter(_ -> alternatives.size() > 1)
            .map(choice -> choice.formatted(found, listed(alternatives)))
            .orElseGet(() -> message.formatted(found, swap.due()));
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
    private static WordSwap swap(LexicalReplacement entry, WordingCase regard) {
        return new WordSwap(
            Pattern.compile(regard.flagged(entry.pattern())), entry.replacement()
        );
    }
}
