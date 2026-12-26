package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureListMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.AnonymizedNames;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rejects a list item that opens with a label written inline, ahead of its text on the same line.
 *
 * <p>A label is an italic or bold phrase of up to sixty characters ended by a colon or a period, as
 * in {@code _Resizing:_ The subresource ...}, or one to six capitalized words ended by a colon or a
 * period, as in {@code Dividend Payments. A fund ...}. The topic of a numbered paragraph is named by
 * a bold paragraph header in sentence case standing alone on the line of the item, with the text
 * below it, and a note is written as an admonition block. A bold paragraph header alone on its line
 * is therefore no label, nor is an answer word such as {@code Yes} opening an item, nor a word whose
 * period belongs to an abbreviation, as in {@code Dr. Smith}, nor an initial followed by a lowercase
 * word, as in {@code Gmina Ł. pozwała}, whose period belongs to an anonymized name.
 */
record InlineLabel() implements BuiltInCheck {

    private static final Pattern MARKER = Pattern.compile(
        "^[ \\t]*(?:\\.+|\\*+|-|\\d+\\.|[a-zA-Z]\\.|[IVXivx]+\\))[ \\t]+"
    );

    private static final Pattern FORMATTED = Pattern.compile(
        "(?<label>(__?|\\*\\*?)([^_*\\s][^_*]{0,59}?)(?:[:.]\\2|\\2[:.]))[ \\t]+\\S"
    );

    private static final String WORD = "\\p{Lu}[\\p{L}\\p{N}'\\u2019-]*";

    private static final Pattern PLAIN = Pattern.compile(
        "(?<label>(" + WORD + "(?:[ \\t]+(?:" + WORD + "|\\(\\p{Lu}[\\p{L}\\p{N}]*\\))){0,5})([:.]))[ \\t]+(?<next>\\S)"
    );

    private static final Set<String> ANSWERS = Set.of("yes", "no", "tak", "nie");

    private static final Set<String> NOTES = Set.of("note", "uwaga");

    private static final String PERIOD = ".";

    @Override
    public RuleId id() {
        return StructureReading.rule("InlineLabel");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        LabelReading reading = new LabelReading(
            new ClosingAbbreviation(parsed.document().language()), parsed.document().language()
        );
        return new StructureReading(parsed).lines().stream()
            .filter(StructureLine::markup)
            .filter(line -> new ListMarker(line).written().isPresent())
            .flatMap(line -> label(line, reading).stream())
            .toList();
    }

    private static Optional<Finding> label(StructureLine line, LabelReading reading) {
        String text = line.written().text();
        Matcher marker = MARKER.matcher(text);
        return Optional.of(marker)
            .filter(Matcher::find)
            .flatMap(
                found -> formatted(line, text, found.end(), reading.language())
                    .or(() -> plain(line, text, found.end(), reading))
            );
    }

    private static Optional<Finding> formatted(StructureLine line, String text, int start, Language language) {
        Matcher formatted = FORMATTED.matcher(text).region(start, text.length());
        return Optional.of(formatted)
            .filter(Matcher::lookingAt)
            .map(found -> finding(line, found, found.group(3), language));
    }

    private static Optional<Finding> plain(StructureLine line, String text, int start, LabelReading reading) {
        Matcher plain = PLAIN.matcher(text).region(start, text.length());
        return Optional.of(plain)
            .filter(Matcher::lookingAt)
            .filter(found -> labeling(found, reading.abbreviation()))
            .filter(found -> !anonymized(text, found))
            .map(found -> finding(line, found, found.group(2), reading.language()));
    }

    /*
     * An answer word opening an item, or a word whose period belongs to an abbreviation, stands where
     * a label would without being one. A period followed by a number is the period of an abbreviation
     * that numbers what it names, as in "Ust. 1" or "Fig. 2".
     */
    private static boolean labeling(Matcher found, ClosingAbbreviation abbreviation) {
        String words = found.group(2);
        boolean answer = ANSWERS.contains(words.toLowerCase(Locale.ROOT));
        boolean numbered = Character.isDigit(found.group("next").codePointAt(0));
        boolean abbreviated = PERIOD.equals(found.group(3)) && (numbered || shortened(words, abbreviation));
        return !answer && !abbreviated;
    }

    /*
     * A period closing an initial, as in "Gmina Ł. pozwała", belongs to an anonymized name when a
     * lowercase word follows it, so the words before it open the sentence of the item rather than
     * labeling it.
     */
    private static boolean anonymized(String text, Matcher found) {
        int period = found.end("label");
        return new AnonymizedNames(text).continuations().stream().anyMatch(
            run -> run.start() < period && period < run.end() && text.substring(period, run.end() - 1).isBlank()
        );
    }

    /*
     * An abbreviation opening a sentence is capitalized, as "Ust." is, while the dictionary knows it
     * in lowercase, so both cases are asked about.
     */
    private static boolean shortened(String words, ClosingAbbreviation abbreviation) {
        return abbreviation.closes(words + PERIOD) || abbreviation.closes(words.toLowerCase(Locale.ROOT) + PERIOD);
    }

    /*
     * The label is reported from its first character to the colon or period and the closing markup
     * that end it, which is everything before the space that separates it from the text of the item.
     */
    private static Finding finding(StructureLine line, Matcher found, String words, Language language) {
        String written = found.group("label");
        boolean note = NOTES.contains(words.strip().toLowerCase(Locale.ROOT));
        StructureListMessage message = note ? StructureListMessage.INLINE_NOTE : StructureListMessage.INLINE_LABEL;
        return new Finding(
            line.span(found.start("label") + 1, found.end("label")),
            WordingCatalog.carried().formatted(message, language, written), Optional.empty()
        );
    }

    /*
     * The reading of the abbreviations a label period may close, and the language findings are worded in.
     */
    private record LabelReading(ClosingAbbreviation abbreviation, Language language) {
    }
}
