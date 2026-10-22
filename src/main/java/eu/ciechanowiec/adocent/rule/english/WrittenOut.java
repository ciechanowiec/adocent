package eu.ciechanowiec.adocent.rule.english;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.ParsedHeading;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The places where an expanded form is the one a careful writer means, so no contraction is due.
 *
 * <p>Five readings keep a form written out. Emphasis on the form itself, as in {@code _do not_},
 * stresses the words a contraction would swallow. An emphasized run of more than three words, or
 * one carrying punctuation, is a quoted or highlighted passage rather than stress, and is read as
 * ordinary wording. A sentence opening with {@code Do not} or {@code Never} states a prohibition,
 * and a sentence carrying {@code shall} or {@code must} states a requirement, both of which take
 * their weight from the full form throughout. A heading names its topic rather than being spoken.
 * And {@code that is} directly after a noun opens a relative clause, where {@code that's} would read
 * as a demonstrative.
 *
 * <p>The sentences are the ones the document model splits its prose into, so an abbreviation inside
 * a sentence does not end it, and their wording is read from the masked view, so a URL or a macro
 * target carries no requirement word into them.
 *
 * @param unmarked the masked document text, line feeds included, with valid italic delimiters blanked
 * @param emphases the zero-based, end-exclusive bounds of stressed content in that text
 * @param headings the one-based expanded positions of heading lines
 * @param solemn   the spans of the prohibitions and requirements the prose writes
 */
record WrittenOut(
    String unmarked, List<Bounds> emphases, Set<Integer> headings, List<SourceSpan> solemn
) {

    private static final WordReadings READINGS = new WordReadings(Language.ENGLISH);

    private static final Pattern BOLD = Pattern.compile(
        "\\*\\*(\\S(?:[^*\\n]*\\S)?)\\*\\*|(?<![\\p{L}\\p{N}_*\\\\])\\*(\\S(?:[^*\\n]*\\S)?)\\*(?![\\p{L}\\p{N}_*])"
    );

    private static final Pattern STRESS = Pattern.compile("(?U)\\p{L}+(?:'\\p{L}+)?(?:\\s+\\p{L}+(?:'\\p{L}+)?){0,2}");

    private static final Pattern PROHIBITION = Pattern.compile("(?iU)^(?:do\\s+not|never)\\b");

    private static final Pattern REQUIREMENT = Pattern.compile("(?iU)\\b(?:shall|must)\\b");

    private static final Pattern OPENING = Pattern.compile("(?U)^[^\\p{L}]*");

    private static final Pattern PRECEDING = Pattern.compile("(?U)(\\p{L}+)\\h*\\n?\\h*\\z");

    private static final String RELATIVE = "that is";

    /*
     * Room for the longest word a dictionary reads and the spaces and line break before the pronoun,
     * so the preceding word is found without reading the document from its start.
     */
    private static final int REACH = 120;

    /**
     * Copies the collections so that the reading stays the reading it was made as.
     */
    WrittenOut {
        emphases = List.copyOf(emphases);
        headings = Set.copyOf(headings);
        solemn = List.copyOf(solemn);
    }

    /**
     * Reads a parsed document and its masked wording.
     *
     * @param parsed the parsed document
     * @param masked the same-position author wording, with emphasis markup intact
     * @return the places where the written-out forms stay
     */
    static WrittenOut of(ParsedDocument parsed, DocumentSource masked) {
        String written = masked.text();
        TermText text = new TermText(written);
        Stream<Bounds> italic = text.italics().stream().map(span -> new Bounds(span.start(), span.end()));
        Stream<Bounds> bold = BOLD.matcher(written).results().map(WrittenOut::content);
        List<Bounds> emphases = Stream.concat(italic, bold)
            .filter(bounds -> STRESS.matcher(text.unmarked().substring(bounds.start(), bounds.end())).matches())
            .toList();
        Set<Integer> headings = parsed.facts().headings().stream()
            .map(ParsedHeading::position).collect(Collectors.toUnmodifiableSet());
        Map<Line, String> lines = new HashMap<>();
        masked.lines().forEach(
            line -> lines.putIfAbsent(new Line(line.path(), line.number()), new TermText(line.text()).unmarked())
        );
        List<SourceSpan> solemn = parsed.document().sentences().stream()
            .map(Sentence::span)
            .filter(span -> states(wording(span, lines)))
            .toList();
        return new WrittenOut(text.unmarked(), emphases, headings, solemn);
    }

    /**
     * Says whether the form at a place stays written out for any reason other than its grammar.
     *
     * @param position the one-based expanded position of the line the form is on
     * @param line     the line the form is on
     * @param offset   the zero-based offset of the form in the masked text
     * @param match    the form within the line
     * @return whether the form stays written out
     */
    boolean kept(int position, SourceLine line, int offset, MatchResult match) {
        return this.headings().contains(position)
            || this.emphasized(offset + match.start(), offset + match.end())
            || this.solemn(line, match.start() + 1);
    }

    /**
     * Says whether a {@code that is} at an offset opens a relative clause after its noun.
     *
     * @param matched the expanded form as written
     * @param start   the zero-based offset of the form in the masked text
     * @return whether the form is a relative {@code that is}
     */
    boolean relative(String matched, int start) {
        if (!RELATIVE.equalsIgnoreCase(matched)) {
            return false;
        }
        Matcher preceding = PRECEDING.matcher(this.unmarked().substring(Math.max(0, start - REACH), start));
        return preceding.find() && noun(preceding.group(1));
    }

    private boolean emphasized(int start, int end) {
        return this.emphases().stream().anyMatch(bounds -> bounds.start() < end && start < bounds.end());
    }

    private boolean solemn(SourceLine line, int column) {
        return this.solemn().stream().anyMatch(
            span -> span.path().equals(line.path())
                && before(span.startLine(), span.startColumn(), line.number(), column)
                && before(line.number(), column, span.endLine(), span.endColumn())
        );
    }

    private static boolean before(int line, int column, int otherLine, int otherColumn) {
        boolean earlierLine = line < otherLine;
        boolean sameLine = line == otherLine && column <= otherColumn;
        return earlierLine || sameLine;
    }

    private static boolean states(String sentence) {
        String opened = OPENING.matcher(sentence).replaceFirst("");
        return PROHIBITION.matcher(opened).find() || REQUIREMENT.matcher(sentence).find();
    }

    private static String wording(SourceSpan span, Map<Line, String> lines) {
        return IntStream.rangeClosed(span.startLine(), span.endLine())
            .mapToObj(
                number -> {
                    String text = lines.getOrDefault(new Line(span.path(), number), "");
                    int from = number == span.startLine() ? Math.min(text.length(), span.startColumn() - 1) : 0;
                    int to = number == span.endLine() ? Math.min(text.length(), span.endColumn()) : text.length();
                    return text.substring(from, Math.max(from, to));
                }
            ).collect(Collectors.joining(" "));
    }

    private static boolean noun(String word) {
        List<String> tags = READINGS.of(word).stream()
            .map(reading -> String.valueOf(reading.getPOSTag())).toList();
        return tags.stream().anyMatch(tag -> tag.startsWith("NN"))
            && tags.stream().noneMatch(tag -> tag.startsWith("VBD") || tag.startsWith("VBN") || tag.startsWith("MD"));
    }

    private static Bounds content(MatchResult bold) {
        int group = bold.start(1) >= 0 ? 1 : 2;
        return new Bounds(bold.start(group), bold.end(group));
    }

    /**
     * The zero-based, end-exclusive bounds of emphasized content.
     *
     * @param start the first content character
     * @param end   one past the last content character
     */
    record Bounds(int start, int end) {
    }

    private record Line(Path path, int number) {
    }
}
