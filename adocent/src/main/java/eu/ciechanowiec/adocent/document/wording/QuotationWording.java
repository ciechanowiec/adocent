package eu.ciechanowiec.adocent.document.wording;

import eu.ciechanowiec.adocent.document.bibliography.CitationBody;
import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Exact inline excerpts supported by quotations or source titles already present in this document.
 *
 * @param evidence the explicitly quoted or titled originals available locally
 */
public record QuotationWording(Set<String> evidence) {

    private static final Pattern INLINE = Pattern.compile("\"([^\"\n]+)\"");

    private static final Pattern CURVED = Pattern.compile("([\"'])`([^\n]+?)`\\1");

    /*
     * The AsciiDoc apostrophe after a letter or a digit, as in patients`' views. A backtick there
     * opens no monospaced span, because a span opens only away from a word.
     */
    private static final Pattern APOSTROPHE = Pattern.compile("(?<=[\\p{L}\\p{N}])`(?=')");

    private static final int QUOTED = 2;

    private static final int MARK = 2;

    private static final char BLANK = ' ';

    /*
     * Signs that stand for the backtick of an open quotation mark until inline notation is protected.
     * Neither is a character a document writes, and neither is whitespace, so a pattern reading a
     * span of notation reads through them as it read through the backtick.
     */
    private static final char OPENING = 1;

    private static final char CLOSING = 2;

    private static final char APOSTROPHE_MARK = 3;

    private static final char QUOTE = '\'';

    private static final char LINE_END = '\n';

    /*
     * The citation originals and the quotation-block lines of a document, each read once while the
     * document is recent. Reading either costs a pass over the whole document, and every author
     * wording view is built from them, while rules build such a view once per list item or line. The
     * sources are a value, so a document read twice is remembered under the same key, and a lint run
     * holds one document.
     */
    private static final BoundedMemory<Cited, Set<String>> CITED = BoundedMemory.ofDocuments();

    private static final BoundedMemory<DocumentSource, List<String>> BLOCKS = BoundedMemory.ofDocuments();

    /**
     * Copies the available originals.
     */
    public QuotationWording {
        evidence = Set.copyOf(evidence);
    }

    /**
     * Reads already declared citation and title originals from one document.
     *
     * @param source       the expanded sources supplying the original wording
     * @param bibliography the bibliography entries those sources declare
     */
    public QuotationWording(DocumentSource source, List<BibliographyEntry> bibliography) {
        this(CITED.recalled(new Cited(source, bibliography), read -> cited(read.source(), read.bibliography())));
    }

    /**
     * Collects explicitly delimited citation payloads resolving to bibliography entries.
     *
     * @param source       the expanded sources supplying the citations
     * @param bibliography the bibliography entries those sources declare
     * @return the exact payloads and declared source titles
     */
    private static Set<String> cited(DocumentSource source, List<BibliographyEntry> bibliography) {
        String written = source.text();
        Set<String> sources = bibliography.stream()
            .map(entry -> entry.anchor().id()).collect(Collectors.toUnmodifiableSet());
        Set<Integer> excluded = new AuthorWording(source).excluded();
        Stream<String> citations = FootnoteMarkup.in(source, excluded).stream()
            .map(note -> new CitationBody(written.substring(note.bodyStart(), note.end() - 1), note.bodyStart()))
            .filter(body -> body.citation(sources)).flatMap(body -> body.items().stream())
            .flatMap(item -> item.quote().stream()).map(quote -> quote.replace("\\]", "]"));
        Stream<String> titles = bibliography.stream()
            .map(entry -> entry.fields().getOrDefault(CommonField.TITLE, ""));
        return Stream.concat(citations, titles).filter(text -> !text.isBlank())
            .collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Adds explicit quotation-block lines to the supplied citation originals.
     *
     * @param source the expanded sources containing quotation blocks
     * @return the combined local evidence
     */
    public QuotationWording withBlocks(DocumentSource source) {
        List<String> blocks = BLOCKS.recalled(source, QuotationWording::blocks);
        return new QuotationWording(
            Stream.concat(this.evidence().stream(), blocks.stream()).collect(Collectors.toSet())
        );
    }

    private static List<String> blocks(DocumentSource source) {
        String[] originals = FootnoteMarkup.blanked(source, new VerbatimRegions(source).lines()).split("\n", -1);
        return new QuotationLines(source).lines().stream()
            .map(number -> originals[number - 1]).filter(text -> !text.isBlank()).toList();
    }

    /**
     * Finds the backticks of every AsciiDoc quotation mark and apostrophe.
     *
     * <p>Each renders together with the quote character beside it as one curved quotation mark or
     * apostrophe, so the backtick is a mark of formatting rather than a character a reader is shown.
     *
     * @param text the prose to read
     * @return the zero-based offsets of the backticks, in ascending order
     */
    public static IntStream backticks(String text) {
        IntStream quoted = quotations(text)
            .flatMapToInt(quotation -> IntStream.of(quotation.start() + 1, quotation.end() - MARK));
        return IntStream.concat(quoted, apostrophes(text).mapToInt(MatchResult::start)).sorted();
    }

    /**
     * Finds every quotation in AsciiDoc quotation marks, such as {@code "`word`"} or {@code '`word`'}.
     *
     * <p>Each match opens at the quote character of the opening mark and closes after the quote
     * character of the closing mark, and its first group is that quote character.
     *
     * @param text the prose to read
     * @return the quotations, in the order they are written
     */
    public static Stream<MatchResult> quotations(String text) {
        return CURVED.matcher(text).results();
    }

    /**
     * Finds every AsciiDoc apostrophe, as in {@code patients`'}, outside the closing marks of quotations.
     *
     * <p>The closing mark of a single quotation is written as an apostrophe is, so the closing marks
     * {@link #quotations(String)} pairs are not read as apostrophes.
     *
     * @param text the prose to read
     * @return the apostrophes, each matching its backtick, in the order they are written
     */
    public static Stream<MatchResult> apostrophes(String text) {
        StringBuilder rest = new StringBuilder(text);
        quotations(text).forEach(quotation -> rest.setCharAt(quotation.end() - MARK, OPENING));
        return APOSTROPHE.matcher(rest).results();
    }

    /**
     * Blanks a single-line straight-quoted excerpt only when an available original contains it exactly.
     *
     * @param written the original inline wording
     * @return the same-length text with established excerpts blanked
     */
    public String masked(String written) {
        return INLINE.matcher(written).replaceAll(
            match -> this.evidence().stream().anyMatch(original -> original.contains(match.group(1)))
                ? " ".repeat(match.group().length()) : Matcher.quoteReplacement(match.group())
        );
    }

    /**
     * Opens every quotation in AsciiDoc quotation marks the author wrote in their own words.
     *
     * <p>The backtick of each quotation mark is replaced by a sign that no inline notation reads, so
     * it is not taken for one of a monospaced span, while a monospaced span or a passthrough holding
     * the whole quotation still protects it. {@link #read(String, QuotedReading)} reads the quotation marks once
     * that notation has been protected. A quotation an available original contains exactly is
     * blanked whole, quotation marks included. The backtick of an AsciiDoc apostrophe is replaced the
     * same way.
     *
     * @param written the inline wording, after {@link #masked(String)}
     * @return the same-length text with the author's own quotations marked open
     */
    String opened(String written) {
        return this.opening(written, 0);
    }

    /**
     * Opens every quotation in AsciiDoc quotation marks as {@link #opened(String)} does, keeping the
     * quotation marks of a quotation an available original contains exactly.
     *
     * <p>This is the reading of every view but the one keeping quotations without their marks: the
     * quote characters around any quotation are punctuation. {@link
     * #read(String, QuotedReading)} reads the marks once inline notation has been protected.
     *
     * @param written the inline wording, after {@link #masked(String)}
     * @return the same-length text with the author's own quotations marked open
     */
    String marked(String written) {
        return this.opening(written, 1);
    }

    private String opening(String written, int kept) {
        StringBuilder opened = new StringBuilder(written);
        for (MatchResult quotation : CURVED.matcher(written).results().toList()) {
            if (this.evidence().stream().anyMatch(original -> original.contains(quotation.group(QUOTED)))) {
                opened.replace(
                    quotation.start() + kept, quotation.end() - kept,
                    " ".repeat(quotation.end() - quotation.start() - 2 * kept)
                );
            } else {
                opened.setCharAt(quotation.start() + 1, OPENING);
                opened.setCharAt(quotation.end() - MARK, CLOSING);
            }
        }
        APOSTROPHE.matcher(opened).results().toList()
            .forEach(apostrophe -> opened.setCharAt(apostrophe.start(), APOSTROPHE_MARK));
        return opened.toString();
    }

    /**
     * Reads the quotation marks {@link #opened(String)} or {@link #marked(String)} left open, once
     * inline notation has been protected.
     *
     * @param protectedText the opened or marked wording, with its inline notation blanked
     * @param reading       how the quotations and their quotation marks are read
     * @return the same-length wording with every open quotation mark and apostrophe read
     */
    static String read(String protectedText, QuotedReading reading) {
        StringBuilder read = new StringBuilder(protectedText);
        boolean inside = false;
        for (int at = 0; at < read.length(); at++) {
            inside = readAt(read, reading, at, inside);
        }
        return read.toString();
    }

    private static boolean readAt(StringBuilder read, QuotedReading reading, int at, boolean inside) {
        char mark = read.charAt(at);
        if (mark == OPENING || mark == CLOSING) {
            return readMark(read, reading, at);
        }
        readWithin(read, at, inside);
        return inside;
    }

    /*
     * The backtick of a quotation mark is blanked, and so is its quote character when the reading
     * opens the quotation. A muted reading blanks everything up to the closing mark.
     */
    private static boolean readMark(StringBuilder read, QuotedReading reading, int at) {
        boolean opening = read.charAt(at) == OPENING;
        read.setCharAt(at, BLANK);
        blankQuote(read, reading, opening ? at - 1 : at + 1);
        return opening && reading == QuotedReading.MUTED;
    }

    /*
     * A muted quotation is blanked up to its closing mark, though its line ends stay, and an
     * apostrophe outside it reads as one quote character after its word.
     */
    private static void readWithin(StringBuilder read, int at, boolean inside) {
        char mark = read.charAt(at);
        if (inside && mark != LINE_END) {
            read.setCharAt(at, BLANK);
        } else if (mark == APOSTROPHE_MARK) {
            read.setCharAt(at, QUOTE);
            read.setCharAt(at + 1, BLANK);
        }
    }

    private static void blankQuote(StringBuilder read, QuotedReading reading, int at) {
        if (reading == QuotedReading.OPENED) {
            read.setCharAt(at, BLANK);
        }
    }

    /**
     * How a view of the wording reads a quotation in AsciiDoc quotation marks.
     *
     * <p>Every reading blanks the backtick of a quotation mark and reads an AsciiDoc apostrophe as
     * one apostrophe right after the word it belongs to, with the place of its quote character left
     * blank. The readings differ in what they show of the quotation itself.
     */
    public enum QuotedReading {

        /**
         * The words of the quotation are wording, and its quote characters stay where they are
         * written as punctuation, so a rule reading a quotation mark beside a comma or a period
         * still reads it there.
         */
        PUNCTUATED,

        /**
         * The words of the quotation are wording, and its quotation marks are blanked whole.
         */
        OPENED,

        /**
         * The words of the quotation are blanked, and its quote characters stay as punctuation, so
         * a rule judging the grammar of the sentence around the quotation leaves the quotation out.
         */
        MUTED
    }

    private record Cited(DocumentSource source, List<BibliographyEntry> bibliography) {
    }
}
