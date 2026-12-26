package eu.ciechanowiec.adocent.rule.prose.corpus;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.lexicon.LexicalReplacement;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A corpus of wording no body prose may carry, each entry with the wording written in its place.
 *
 * <p>The corpus is compiled into one expression with one group per entry, so a line is walked once
 * however many hundred entries the corpus holds, and the group that matched says which entry
 * matched. The message names both the wording found and the wording due, because for these rules the
 * repair is a word rather than a rewrite.
 *
 * @param pattern      the expression matching any entry of the corpus, one group per entry
 * @param replacements the wording due for each entry, in the order the groups are numbered
 * @param message      what the rule says, with the wording found and the wording due filled into it
 */
public record SwapSweep(Pattern pattern, List<String> replacements, String message) {

    /**
     * Copies the replacements so that the corpus stays the corpus the rule declared.
     */
    public SwapSweep {
        replacements = List.copyOf(replacements);
    }

    /**
     * Reads one corpus of swaps the JAR carries.
     *
     * @param corpus  the name of the corpus
     * @param message what the rule says about wording it found
     * @return the sweep, ready to read a document
     */
    public static SwapSweep of(String corpus, String message) {
        List<LexicalReplacement> entries = new LexicalCorpus("prose/" + corpus).replacements();
        return new SwapSweep(
            Pattern.compile(
                ProseCorpus.CASELESS + ProseCorpus.WHOLE.formatted(
                    entries.stream().map(sides -> "(%s)".formatted(sides.pattern())).collect(Collectors.joining("|"))
                )
            ),
            entries.stream().map(LexicalReplacement::replacement).toList(),
            message
        );
    }

    /**
     * Finds every stretch of body prose the corpus objects to.
     *
     * @param parsed the document to read
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> found(ParsedDocument parsed) {
        return new ProseReading(parsed).lines().stream().flatMap(this::on).toList();
    }

    /**
     * Finds every stretch of body prose the corpus objects to, the author's own quotations included.
     *
     * @param parsed the document to read
     * @return one finding for each match, at the columns the match covers
     */
    public List<Finding> foundWithQuotations(ParsedDocument parsed) {
        return new ProseReading(parsed).quotingLines().stream().flatMap(this::on).toList();
    }

    @Override
    public List<String> replacements() {
        return List.copyOf(this.replacements);
    }

    private Stream<Finding> on(ProseLine line) {
        return this.pattern()
            .matcher(line.unmarked())
            .results()
            .map(match -> line.found(match, this.said(line, match)));
    }

    private String said(ProseLine line, MatchResult match) {
        return this.message().formatted(line.matched(match), this.due(match));
    }

    private String due(MatchResult match) {
        return IntStream.rangeClosed(1, match.groupCount())
            .filter(group -> Optional.ofNullable(match.group(group)).isPresent())
            .mapToObj(group -> this.replacements().get(group - 1))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No entry matched %s".formatted(match.group())));
    }
}
