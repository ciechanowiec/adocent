package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a flat series of three or more items missing the final comma.
 *
 * <p>Without the final comma the last two items can be read as one compound item, and which reading
 * is meant depends on knowledge the reader may not have. The comma costs one character and settles
 * it.
 *
 * <p>A series is read only where it ends a sentence, one series at a time, and it is reported at the
 * conjunction, which is exactly where the comma is due. Its items are one to five words, or a code
 * span, holding no comma and no {@code and} or {@code or} of their own, and the first item is the word
 * written directly before the first comma. A series of single words is always read as one.
 *
 * <p>Commas also set off phrases and clauses, so a series with an item of several words is reported
 * only when it shows itself to be a series: it has at least two commas, or every item after the first
 * opens with an article or a possessive. Even then, an item between commas that opens with a preposition,
 * a subordinator, a relative word, a negation, a form of {@code be} or an adverb such as {@code also} is
 * a phrase or a clause set off by commas, and an item opening with {@code for example}, {@code such as}
 * or {@code including}, like a first comma closing one of them, begins an aside. Such a series is left
 * alone rather than guessed at. {@link SeriesOpening} then judges by the parts of speech whether the
 * words before the first comma are an item or introduce the sentence, as {@code When done, commit and
 * push.} does. A period followed by a digit is a decimal point, not a sentence end.
 */
record OxfordComma() implements BuiltInCheck {

    private static final String WORD = "[\\p{L}\\p{N}][\\p{L}\\p{N}'\\-]*";

    private static final String ITEM_WORD = "(?!(?:and|or)(?![\\p{L}\\p{N}'\\-]))" + WORD;

    private static final Pattern LAST = Pattern.compile(
        "(?<![\\p{L}\\p{N}_'\\-])(and|or)\\s+(%s(?:\\s+%s){0,4})\\s*(?=[.!?](?!\\p{N})|$)".formatted(
            ITEM_WORD, ITEM_WORD
        ),
        Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ITEM = Pattern.compile(
        "%s(?:\\s+%s){0,4}".formatted(ITEM_WORD, ITEM_WORD), Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CODE = Pattern.compile("`[^`]+`");

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final Pattern SENTENCE_END = Pattern.compile("[.!?;]\\s+");

    private static final Pattern WORDED_END = Pattern.compile(".*[\\p{L}\\p{N}]", Pattern.DOTALL);

    private static final List<String> ASIDES = List.of(
        "for example", "for instance", "e.g.", "i.e.", "such as", "including"
    );

    private static final String COMMA = ",";

    private static final String SENTENCE_MARKS = ".!?";

    private static final char FILLER = 'c';

    /*
     * The group the conjunction is matched in, which is where the missing comma belongs.
     */
    private static final int CONJUNCTION = 1;

    /*
     * The group the last item is matched in.
     */
    private static final int FINAL = 2;

    @Override
    public RuleId id() {
        return ProseReading.rule("OxfordComma");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new ProseReading(parsed).lines().stream().flatMap(OxfordComma::on).toList();
    }

    private static Stream<Finding> on(ProseLine line) {
        String text = itemized(line);
        return LAST.matcher(text)
            .results()
            .filter(match -> series(text, match))
            .map(match -> line.found(match, CONJUNCTION, said(line.matched(match, CONJUNCTION))));
    }

    /*
     * The prose with its emphasis marks read as spaces, and each code span, which the prose view
     * blanks, filled in as one word, so that a code span counts as an item. Every column stays.
     */
    private static String itemized(ProseLine line) {
        StringBuilder text = new StringBuilder(line.unmarked());
        String written = line.written().text();
        CODE.matcher(written)
            .results()
            .filter(span -> span.end() <= text.length())
            .filter(span -> text.substring(span.start(), span.end()).isBlank())
            .forEach(span -> filled(text, span));
        return text.toString();
    }

    /*
     * A code span that ends with a sentence mark ends its sentence too, so the mark is kept in place
     * of the closing backtick.
     */
    private static void filled(StringBuilder text, MatchResult span) {
        IntStream.range(span.start(), span.end()).forEach(at -> text.setCharAt(at, FILLER));
        char closing = span.group().charAt(span.group().length() - 2);
        if (SENTENCE_MARKS.indexOf(closing) >= 0) {
            text.setCharAt(span.end() - 1, closing);
        }
    }

    /*
     * The parts before the conjunction, split at their commas, are read from the right for as long as each
     * is an item. The series may start at any of the commas passed, with the word before that comma as its
     * first item, and the first comma that settles the question decides.
     */
    private static boolean series(String text, MatchResult match) {
        String before = text.substring(0, match.start());
        List<String> parts = TaggedSeries.divided(before);
        return !before.isBlank() && !before.strip().endsWith(COMMA)
            && IntStream.iterate(parts.size() - 1, index -> index > 0, index -> index - 1)
                .takeWhile(index -> between(parts.get(index)))
                .mapToObj(index -> candidate(parts, index, match))
                .flatMap(Optional::stream)
                .filter(opening -> opening.lists() || opening.setsOff())
                .findFirst()
                .filter(SeriesOpening::lists)
                .isPresent();
    }

    private static Optional<SeriesOpening> candidate(List<String> parts, int index, MatchResult match) {
        List<String> middle = parts.subList(index, parts.size()).stream().map(String::strip).toList();
        return opener(parts, index - 1) && reported(middle, match.group(FINAL))
            ? judged(parts, index - 1, match.group()) : Optional.empty();
    }

    /*
     * The first item is the word before the first comma of the series, unless that comma closes an
     * aside such as "for example", which is set off rather than listed.
     */
    private static boolean opener(List<String> parts, int at) {
        String lowered = parts.get(at).stripTrailing().toLowerCase(Locale.ROOT);
        return WORDED_END.matcher(lowered).matches() && ASIDES.stream().noneMatch(lowered::endsWith);
    }

    /*
     * The words before the comma are judged in their sentence, which opens in the first part of the line or
     * in a part holding the end of the sentence before it.
     */
    private static Optional<SeriesOpening> judged(List<String> parts, int at, String closing) {
        int opened = IntStream.range(0, parts.size()).filter(part -> ended(parts.get(part)) > 0).max().orElse(0);
        String before = String.join(COMMA, parts.subList(opened, parts.size())).substring(ended(parts.get(opened)));
        return at < opened ? Optional.empty() : new TaggedSeries(before.stripLeading(), closing).opening(at - opened);
    }

    private static int ended(String part) {
        return SENTENCE_END.matcher(part).results().mapToInt(MatchResult::end).max().orElse(0);
    }

    private static boolean between(String part) {
        return !part.isEmpty() && Character.isWhitespace(part.charAt(0)) && ITEM.matcher(part.strip()).matches();
    }

    private static boolean reported(List<String> middle, String last) {
        List<String> later = Stream.concat(middle.stream(), Stream.of(last)).toList();
        boolean single = later.stream().allMatch(item -> words(item).size() == 1);
        boolean marked = middle.size() > 1 || later.stream().allMatch(
            item -> SeriesWords.DETERMINERS.contains(opening(item))
        );
        boolean setOff = middle.stream().map(OxfordComma::opening)
            .anyMatch(word -> SeriesWords.SETTING_OFF.contains(word) || SeriesWords.INSERTING.contains(word))
            || later.stream().anyMatch(OxfordComma::aside);
        boolean shown = marked && !setOff;
        return single || shown;
    }

    private static boolean aside(String item) {
        String lowered = item.toLowerCase(Locale.ROOT);
        return ASIDES.stream().anyMatch(lowered::startsWith);
    }

    private static String opening(String item) {
        return words(item).getFirst().toLowerCase(Locale.ROOT);
    }

    private static List<String> words(String item) {
        return List.of(SPACES.split(item.strip()));
    }

    private static String said(String conjunction) {
        return "Series before '%s' is missing the comma that separates its last two items".formatted(conjunction);
    }
}
