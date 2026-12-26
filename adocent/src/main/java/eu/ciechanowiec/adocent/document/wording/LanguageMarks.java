package eu.ciechanowiec.adocent.document.wording;

import eu.ciechanowiec.adocent.document.inline.DelimitedQuote;
import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Wording an author marked as written in a named language, with a {@code lang-} role.
 *
 * <p>An inline span carries the role in front of its delimiters, as {@code [.lang-pl]#Terminy
 * płatności#}, and may use the plain span, italic or bold delimiters in their constrained or
 * unconstrained form. A block carries the role on its attribute line, as {@code [.lang-pl]} above
 * a paragraph or a delimited block. A quote carries the role between its quotation marks and its plus
 * signs, as {@code "[.lang-pl]#+Wstęp wolny+#"}, and its wording is read without them. The rules of
 * the document language don't read marked wording, and the rules of the marked language read it
 * instead.
 *
 * @param source the expanded sources to read the marks of
 */
public record LanguageMarks(DocumentSource source) {

    /**
     * An inline span with a language role, the language code in group {@code code}. The span of a
     * quote written between its delimiters leaves the plus signs out of its content.
     */
    public static final Pattern SPAN = Pattern.compile(
        "\\[\\.lang-(?<code>[a-z]{2,3})]"
            + "(?:(?<=\"\\[\\.lang-[a-z]{2,3}])#\\+(?<quote>.+?)\\+#(?=\")|##(.+?)##"
            + "|#([^#\\n]+)#|__(.+?)__|_([^_\\n]+)_|\\*\\*(.+?)\\*\\*|\\*([^*\\n]+)\\*)"
    );

    private static final Pattern QUOTE = Pattern.compile(DelimitedQuote.EXPRESSION);

    private static final Pattern BLOCK = Pattern.compile("^\\[[^]]*\\.lang-([a-z]{2,3})(?![a-z])[^]]*]\\s*$");

    private static final Pattern FENCE = Pattern.compile("={4,}|_{4,}|\\*{4,}|--|\\|===");

    private static final Pattern PREAMBLE = Pattern.compile("(?://.*|\\[[^]]*]|\\[\\[.*]]|\\.[^\\s.].*)");

    private static final Pattern VERBATIM = Pattern.compile("-{4,}|\\.{4,}|\\+{4,}");

    private static final String CONTINUATION = "+";

    private static final char QUOTATION_MARK = '"';

    private static final char SPACE = ' ';

    private static final int CODE = 1;

    /**
     * Blanks inline language roles and their delimiters while preserving the content and offsets.
     *
     * <p>This changes notation alone. The caller must protect quotes, code and other non-authored
     * content before exposing a span to a check that reads across language boundaries.
     *
     * @param text the already protected wording to unmark
     * @return wording of the same length with each inline language wrapper replaced by spaces
     */
    public static String unmarkedInline(String text) {
        return unmarkedInline(text, SPAN.matcher(text).results().toList());
    }

    private static String unmarkedInline(String text, List<MatchResult> found) {
        StringBuilder bare = new StringBuilder(text);
        found.forEach(match -> MarkedLines.outside(bare, match, MarkedLines.content(match)));
        return bare.toString();
    }

    /**
     * Leaves every quote written between its delimiters out of the marked wording.
     *
     * <p>A quote keeps the notation of its source, so a check of notation, such as the form of a date,
     * asks its author for nothing.
     *
     * @return the marks of the same sources, line for line and column for column, with quotes blanked
     */
    public LanguageMarks withoutQuotes() {
        return new LanguageMarks(
            new DocumentSource(
                this.source().lines().stream().map(
                    line -> new SourceLine(
                        line.path(), line.number(),
                        QUOTE.matcher(line.text()).replaceAll(quote -> " ".repeat(quote.group().length()))
                    )
                ).toList()
            )
        );
    }

    /**
     * Gives the lines inside a block marked with a language role.
     *
     * @return the language code of each such line, by its one-based number
     */
    public Map<Integer, String> blocks() {
        Map<Integer, String> marked = new HashMap<>();
        Set<Integer> literal = new VerbatimRegions(this.source()).lines();
        IntStream.rangeClosed(1, this.source().count())
            .filter(number -> !literal.contains(number))
            .forEach(
                number -> BLOCK.matcher(this.source().at(number).text()).results().findFirst()
                    .ifPresent(role -> this.after(number, role.group(CODE), marked))
            );
        return Map.copyOf(marked);
    }

    /**
     * Gives the wording marked as written in one language, line for line and column for column.
     *
     * <p>Every character outside the wording of that language stands as a space. The notation inside
     * the marked wording, such as code and links, is blanked by the same masking that protects it in
     * the rest of the document.
     *
     * @param code    the language code of the marks to read
     * @param notated how the notation of one line is masked
     * @return the lines, each keeping only the wording marked with that code
     */
    public List<SourceLine> in(String code, UnaryOperator<String> notated) {
        return this.in(code, notated, Set.of());
    }

    /**
     * Reads inline spans and only those block lines not assigned to a full language checking pass.
     *
     * @param code    the language code to read
     * @param notated how inline notation is masked
     * @param routed  the expanded lines checked through their paragraph language
     * @return the remaining marked wording at its original positions
     */
    public List<SourceLine> in(String code, UnaryOperator<String> notated, Set<Integer> routed) {
        Map<Integer, String> blocks = new HashMap<>(this.blocks());
        routed.forEach(blocks::remove);
        Set<Integer> protectedLines = Stream.concat(
            new VerbatimRegions(this.source()).lines().stream(), new QuotationLines(this.source()).lines().stream()
        ).collect(Collectors.toUnmodifiableSet());
        MarkedLines reading = new MarkedLines(code, notated, blocks, protectedLines);
        return IntStream.rangeClosed(1, this.source().count())
            .mapToObj(number -> reading.line(this.source().at(number), number))
            .toList();
    }

    private void after(int role, String code, Map<Integer, String> marked) {
        int first = IntStream.rangeClosed(role + 1, this.source().count())
            .dropWhile(position -> PREAMBLE.matcher(this.source().at(position).text().strip()).matches())
            .findFirst().orElse(this.source().count() + 1);
        if (first > this.source().count()) {
            return;
        }
        IntStream.range(role + 1, first).forEach(position -> marked.put(position, code));
        String delimiter = this.source().at(first).text().strip();
        if (!VERBATIM.matcher(delimiter).matches()) {
            boolean fenced = FENCE.matcher(delimiter).matches();
            int start = fenced ? first + 1 : first;
            IntStream.rangeClosed(start, this.source().count())
                .takeWhile(line -> !ended(this.source().at(line).text().strip(), fenced, delimiter))
                .forEach(line -> marked.put(line, code));
        }
    }

    /*
     * A delimited block ends at its own closing delimiter. A paragraph ends at a blank line, at a list
     * continuation, and at a delimiter line, which closes the block that encloses the paragraph, such
     * as the example block a marked paragraph is the only content of.
     */
    private static boolean ended(String text, boolean fenced, String delimiter) {
        if (fenced) {
            return text.equals(delimiter);
        }
        return text.isEmpty() || CONTINUATION.equals(text) || FENCE.matcher(text).matches()
            || VERBATIM.matcher(text).matches();
    }

    /*
     * One reading of the source for one language: which lines a block marks and which lines are
     * literal, read once and applied to every line.
     */
    private record MarkedLines(
        String code, UnaryOperator<String> notated, Map<Integer, String> blocks, Set<Integer> literal
    ) {

        private SourceLine line(SourceLine written, int position) {
            return new SourceLine(written.path(), written.number(), this.kept(written, position));
        }

        private String kept(SourceLine written, int position) {
            if (this.literal().contains(position) || AuthorWording.nonProseLine(written.text())) {
                return blank(written.text());
            }
            return this.marked(written, position);
        }

        private String marked(SourceLine written, int position) {
            if (this.code().equals(this.blocks().get(position))) {
                return this.notated().apply(written.text());
            }
            return spans(written.text(), this.code(), this.notated());
        }

        /*
         * The role and the delimiters of every span are blanked before the notation is masked, so the
         * masking reads the content of a span as the wording it is rather than as a span it protects.
         */
        private static String spans(String text, String code, UnaryOperator<String> notated) {
            List<MatchResult> found = SPAN.matcher(text).results().toList();
            if (found.isEmpty()) {
                return blank(text);
            }
            String masked = notated.apply(unmarkedInline(text, found));
            StringBuilder kept = new StringBuilder(blank(text));
            found.stream()
                .filter(match -> code.equals(match.group("code")))
                .forEach(
                    match -> content(match).ifPresent(
                        group -> kept.replace(
                            match.start(group), match.end(group),
                            quoted(match, notated).orElseGet(
                                () -> masked.substring(match.start(group), match.end(group))
                            )
                        )
                    )
                );
            return kept.toString();
        }

        /*
         * The words of a delimited quote are masked apart from their line, because the notation of the
         * line covers the whole citation footnote they stand in. The quotation marks inside them are
         * blanked, so that no part of the quote is taken for an excerpt of itself and hidden.
         */
        private static Optional<String> quoted(MatchResult match, UnaryOperator<String> notated) {
            return Optional.ofNullable(match.group("quote"))
                .map(quote -> notated.apply(quote.replace(QUOTATION_MARK, SPACE)));
        }

        private static void outside(StringBuilder bare, MatchResult match, Optional<Integer> group) {
            int from = group.map(match::start).orElse(match.end());
            int to = group.map(match::end).orElse(match.end());
            bare.replace(match.start(), from, blank(bare.substring(match.start(), from)));
            bare.replace(to, match.end(), blank(bare.substring(to, match.end())));
        }

        private static Optional<Integer> content(MatchResult match) {
            return IntStream.rangeClosed(CODE + 1, match.groupCount())
                .filter(group -> Optional.ofNullable(match.group(group)).isPresent())
                .boxed()
                .findFirst();
        }

        private static String blank(CharSequence text) {
            return text.toString().replaceAll("[^\n]", " ");
        }
    }
}
