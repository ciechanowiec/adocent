package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The words in capitals that a document writes without standing for other words.
 *
 * <p>An all-capital word that the dictionary of the document's language knows is ordinary wording
 * written in capitals, not an acronym, when it has five letters, stands beside another such word, or
 * alone fills a bold label that opens its line. A Roman numeral written only with I, V and X, a
 * numbering, capitals joined by a dot to a web domain label, as in {@code GOV.UK}, and the label of an
 * admonition paragraph are not acronyms either.
 *
 * @param wording     the author-written wording in the offset space of the occurrences
 * @param occurrences the acronym occurrences that place an offset in its source
 * @param readings    the dictionary readings of the document's language
 * @param numbered    the offsets of the Roman numerals that number the document
 * @param openings    the points at which the document's paragraphs open
 */
record NonAcronyms(
    String wording, AcronymOccurrences occurrences, WordReadings readings, Set<Integer> numbered,
    Set<SourceSpan> openings
) {

    private static final int LONG_WORD = 5;

    private static final Pattern RUN_BEFORE = Pattern.compile("(?:^|[^\\p{L}\\p{N}_])(\\p{Lu}{2,})[ \t\\p{N}]*[ \t]$");

    private static final Pattern RUN_AFTER = Pattern.compile("^[ \t][ \t\\p{N}]*(\\p{Lu}{2,})(?![\\p{L}\\p{N}_])");

    private static final Pattern LABEL_BEFORE = Pattern.compile("^[ \t]*(?:[.*-]+[ \t]+)?\\*{1,2}$");

    private static final Pattern LABEL_AFTER = Pattern.compile("^[:.!]?\\*{1,2}(?:\\s|$)");

    private static final Pattern NUMERAL = Pattern.compile("X{0,3}(?:IX|IV|V?I{0,3})");

    private static final Pattern DOMAIN = Pattern.compile(
        "^\\.(?:gov|uk|com|org|net|edu|mil|pl|eu)(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE
    );

    /*
     * The label of an admonition paragraph, such as NOTE: before its text, is markup that renders the
     * same box as a delimited admonition block, not an acronym of the prose.
     */
    private static final Pattern ADMONITION = Pattern.compile("NOTE|TIP|IMPORTANT|WARNING|CAUTION");

    private static final Pattern LABEL_COLON = Pattern.compile("^:[ \t]+");

    /**
     * Copies the offsets and points so that the reading stays the one it was made as.
     */
    NonAcronyms {
        numbered = Set.copyOf(numbered);
        openings = Set.copyOf(openings);
    }

    /**
     * Reads the words in capitals of a document that are not acronyms.
     *
     * @param wording     the author-written wording in the offset space of the occurrences
     * @param occurrences the acronym occurrences of the document
     * @param readings    the dictionary readings of the document's language
     * @return the reading of the document
     */
    static NonAcronyms of(String wording, AcronymOccurrences occurrences, WordReadings readings) {
        Set<Integer> numbered = new RomanNumbering(occurrences.parsed()).offsets();
        Set<SourceSpan> openings = occurrences.parsed().document().body().paragraphs().stream()
            .map(Paragraph::span).map(NonAcronyms::point).collect(Collectors.toUnmodifiableSet());
        return new NonAcronyms(wording, occurrences, readings, numbered, openings);
    }

    /**
     * Tells whether a word in capitals stands for no other words.
     *
     * @param use the word in capitals
     * @return whether the word is an admonition label, a numeral or a web address, or ordinary wording
     */
    boolean excludes(MatchResult use) {
        return this.admonition(use) || !this.lettered(use) || this.capitalized(use);
    }

    private boolean admonition(MatchResult use) {
        Matcher colon = LABEL_COLON.matcher(this.wording()).region(use.end(), this.wording().length());
        if (!ADMONITION.matcher(use.group()).matches() || !colon.lookingAt()) {
            return false;
        }
        SourceSpan label = this.occurrences().span(use);
        int text = label.startColumn() + use.group().length() + colon.end() - use.end();
        return this.openings().contains(new SourceSpan(label.path(), label.startLine(), text, label.startLine(), text));
    }

    private static SourceSpan point(SourceSpan span) {
        return new SourceSpan(span.path(), span.startLine(), span.startColumn(), span.startLine(), span.startColumn());
    }

    /*
     * A numeral, numbering or a web address is written in capitals without standing for words.
     */
    private boolean lettered(MatchResult use) {
        boolean numeral = this.numbered().contains(use.start()) || NUMERAL.matcher(use.group()).matches();
        return !numeral && !DOMAIN.matcher(this.wording()).region(use.end(), this.wording().length()).lookingAt();
    }

    private boolean capitalized(MatchResult use) {
        String text = this.wording();
        int opening = text.lastIndexOf('\n', use.start() - 1) + 1;
        int closing = text.indexOf('\n', use.end());
        String before = text.substring(opening, use.start());
        String after = text.substring(use.end(), closing < 0 ? text.length() : closing);
        boolean longWord = use.group().length() >= LONG_WORD;
        boolean run = Stream.of(RUN_BEFORE.matcher(before), RUN_AFTER.matcher(after)).filter(Matcher::find)
            .anyMatch(neighbor -> !this.readings().of(neighbor.group(1)).isEmpty());
        boolean label = LABEL_BEFORE.matcher(before).find() && LABEL_AFTER.matcher(after).find();
        boolean placed = longWord || run || label;
        return placed && !this.readings().of(use.group()).isEmpty();
    }
}
