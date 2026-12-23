package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The catalog identifiers whose letters and numbers name a document rather than forming words.
 *
 * <p>A recognized case signature, journal address, European Union act number and authority's file mark
 * each identify a ruling, an act or a case. Their letters, such as {@code WE} in {@code 95/46/WE} or
 * {@code DKN} in {@code DKN.5131.17.2024}, are neither a preposition nor an acronym, and their numbers
 * are no date.
 *
 * <p>An identifier is read within its paragraph, the stretch between two line breaks with nothing but
 * horizontal space between them, because a paragraph ends there and an identifier does not run on into
 * the next one. A case signature cannot cross such a break by its grammar, and an act number and a file
 * mark hold no space at all. Every identifier holds a digit, so a paragraph without one holds none.
 *
 * @param text the original wording
 */
public record LegalIdentifiers(String text) {

    private static final BoundedMemory<String, List<Span>> READ = BoundedMemory.ofDocuments();

    private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\R\\h*\\R");

    private static final Pattern DIGIT = Pattern.compile("[0-9]");

    private static final Pattern EU_ACT_NUMBER = Pattern.compile(
        "(?U)(?<![\\p{L}\\p{N}_/])(?:" + LegalSourceCatalog.euActNumber().pattern()
            + ")(?![\\p{L}\\p{N}_]|/[\\p{L}\\p{N}])"
    );

    /**
     * Reads every European Union act number standing as a whole word, as in {@code (UE) 2016/679},
     * {@code 2006/112/WE} or {@code (WE) nr 1/2003}.
     *
     * @return the act numbers at their original offsets
     */
    public List<MatchResult> euActNumbers() {
        return EU_ACT_NUMBER.matcher(this.text()).results().toList();
    }

    /**
     * Says whether one recognized identifier holds the whole range.
     *
     * @param start the opening offset
     * @param end   the exclusive closing offset
     * @return whether a signature, journal address, act number or file mark contains the range
     */
    public boolean holds(int start, int end) {
        return held(this.read(), start, end);
    }

    /**
     * Reads the identifiers once, for a caller that asks about many ranges of one long text.
     *
     * <p>The memory of the readings is shared by every rule and holds few of them, so rules asking about
     * other texts meanwhile can push a long text out of it between two questions. A caller that keeps
     * what this answers with has the text read once, whatever the other rules ask about.
     *
     * @return whether one recognized identifier holds the whole of a match found in the text
     */
    public Predicate<MatchResult> holding() {
        List<Span> read = this.read();
        return match -> held(read, match.start(), match.end());
    }

    private List<Span> read() {
        return READ.recalled(this.text(), LegalIdentifiers::spans);
    }

    private static boolean held(List<Span> read, int start, int end) {
        return read.stream().anyMatch(span -> span.start() <= start && end <= span.end());
    }

    /*
     * A document reads every candidate of a long text against the same identifiers, so they are read
     * once per text rather than once per candidate. Each paragraph is read on its own, which spares
     * the grammars every paragraph that holds no digit, and its identifiers are placed back at their
     * offsets in the whole text.
     */
    private static List<Span> spans(String text) {
        return paragraphs(text)
            .filter(paragraph -> DIGIT.matcher(text).region(paragraph.start(), paragraph.end()).find())
            .flatMap(paragraph -> placed(text, paragraph))
            .toList();
    }

    private static Stream<Span> placed(String text, Span paragraph) {
        return identifiers(text.substring(paragraph.start(), paragraph.end())).map(
            match -> new Span(paragraph.start() + match.start(), paragraph.start() + match.end())
        );
    }

    private static Stream<Span> paragraphs(String text) {
        List<MatchResult> breaks = PARAGRAPH_BREAK.matcher(text).results().toList();
        return IntStream.rangeClosed(0, breaks.size()).mapToObj(
            at -> new Span(
                at == 0 ? 0 : breaks.get(at - 1).end(), at == breaks.size() ? text.length() : breaks.get(at).start()
            )
        );
    }

    private static Stream<MatchResult> identifiers(String paragraph) {
        Stream<MatchResult> signatures = new CaseSignatures(paragraph).candidates().stream()
            .filter(CaseSignature::validNumerals).map(CaseSignature::match);
        return Stream.of(
            signatures, new JournalReferences(paragraph).matches(),
            new AdministrativeReferences(paragraph).matches().stream(),
            new LegalIdentifiers(paragraph).euActNumbers().stream()
        ).flatMap(spans -> spans);
    }

    /*
     * A stretch of the whole text by its offsets, a paragraph or an identifier, which is all a range is
     * compared against.
     */
    private record Span(int start, int end) {
    }
}
