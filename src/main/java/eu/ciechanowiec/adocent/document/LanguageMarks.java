package eu.ciechanowiec.adocent.document;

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
import java.util.stream.IntStream;

/**
 * Wording an author marked as written in a named language, with a {@code lang-} role.
 *
 * <p>An inline span carries the role in front of its delimiters, as {@code [.lang-pl]#Terminy
 * płatności#}, and may use the plain span, italic or bold delimiters in their constrained or
 * unconstrained form. A block carries the role on its attribute line, as {@code [.lang-pl]} above
 * a paragraph or a delimited block. The rules of the document language don't read marked wording,
 * and the rules of the marked language read it instead.
 *
 * @param source the expanded sources to read the marks of
 */
public record LanguageMarks(DocumentSource source) {

    /**
     * An inline span with a language role, the language code in group {@code code}.
     */
    public static final Pattern SPAN = Pattern.compile(
        "\\[\\.lang-(?<code>[a-z]{2,3})]"
            + "(?:##(.+?)##|#([^#\\n]+)#|__(.+?)__|_([^_\\n]+)_|\\*\\*(.+?)\\*\\*|\\*([^*\\n]+)\\*)"
    );

    private static final Pattern BLOCK = Pattern.compile("^\\[[^]]*\\.lang-([a-z]{2,3})(?![a-z])[^]]*]\\s*$");

    private static final Pattern FENCE = Pattern.compile("={4,}|_{4,}|\\*{4,}|--|\\|===");

    private static final int CODE = 1;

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
        MarkedLines reading = new MarkedLines(code, notated, this.blocks(), new VerbatimRegions(this.source()).lines());
        return IntStream.rangeClosed(1, this.source().count())
            .mapToObj(number -> reading.line(this.source().at(number)))
            .toList();
    }

    private void after(int role, String code, Map<Integer, String> marked) {
        int first = role + 1;
        if (first > this.source().count()) {
            return;
        }
        String delimiter = this.source().at(first).text().strip();
        boolean fenced = FENCE.matcher(delimiter).matches();
        int start = fenced ? first + 1 : first;
        IntStream.rangeClosed(start, this.source().count())
            .takeWhile(line -> !ended(this.source().at(line).text().strip(), fenced, delimiter))
            .forEach(line -> marked.put(line, code));
    }

    private static boolean ended(String text, boolean fenced, String delimiter) {
        return fenced ? text.equals(delimiter) : text.isEmpty();
    }

    /*
     * One reading of the source for one language: which lines a block marks and which lines are
     * literal, read once and applied to every line.
     */
    private record MarkedLines(
        String code, UnaryOperator<String> notated, Map<Integer, String> blocks, Set<Integer> literal
    ) {

        private SourceLine line(SourceLine written) {
            return new SourceLine(written.path(), written.number(), this.kept(written));
        }

        private String kept(SourceLine written) {
            if (this.literal().contains(written.number())) {
                return blank(written.text());
            }
            return this.marked(written);
        }

        private String marked(SourceLine written) {
            if (this.code().equals(this.blocks().get(written.number()))) {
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
            StringBuilder bare = new StringBuilder(text);
            found.forEach(match -> outside(bare, match, content(match)));
            String masked = notated.apply(bare.toString());
            StringBuilder kept = new StringBuilder(blank(text));
            found.stream()
                .filter(match -> code.equals(match.group("code")))
                .forEach(
                    match -> content(match).ifPresent(
                        group -> kept.replace(
                            match.start(group), match.end(group), masked.substring(match.start(group), match.end(group))
                        )
                    )
                );
            return kept.toString();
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
