package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.CommonField;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Exact inline excerpts supported by quotations or source titles already present in this document.
 *
 * @param evidence the explicitly quoted or titled originals available locally
 */
public record QuotationWording(Set<String> evidence) {

    private static final Pattern INLINE = Pattern.compile("\"([^\"\n]+)\"");

    private static final Pattern CURVED = Pattern.compile("([\"'])`([^\n]+?)`\\1");

    private static final int QUOTED = 2;

    private static final int MARK = 2;

    private static final char BLANK = ' ';

    /*
     * Signs that stand for the backtick of an open quotation mark until inline notation is protected.
     * Neither is a character a document writes, and neither is whitespace, so a pattern reading a
     * span of notation reads through them as it read through the backtick.
     */
    private static final char OPENING = (char) 1;

    private static final char CLOSING = (char) 2;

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
     * the whole quotation still protects it. {@link #closed(String)} blanks the quotation marks once
     * that notation has been protected. A quotation an available original contains exactly is
     * blanked whole, quotation marks included.
     *
     * @param written the inline wording, after {@link #masked(String)}
     * @return the same-length text with the author's own quotations marked open
     */
    String opened(String written) {
        StringBuilder opened = new StringBuilder(written);
        for (MatchResult quotation : CURVED.matcher(written).results().toList()) {
            if (this.evidence().stream().anyMatch(original -> original.contains(quotation.group(QUOTED)))) {
                opened.replace(quotation.start(), quotation.end(), " ".repeat(quotation.end() - quotation.start()));
            } else {
                opened.setCharAt(quotation.start() + 1, OPENING);
                opened.setCharAt(quotation.end() - MARK, CLOSING);
            }
        }
        return opened.toString();
    }

    /**
     * Blanks the quotation marks {@link #opened(String)} left open after inline notation was protected.
     *
     * @param protectedText the opened wording, with its inline notation blanked
     * @return the same-length wording with every open quotation mark blanked
     */
    static String closed(String protectedText) {
        StringBuilder closed = new StringBuilder(protectedText);
        for (int at = 0; at < closed.length(); at++) {
            blankMark(closed, at);
        }
        return closed.toString();
    }

    /*
     * An open quotation mark stands where a backtick of an AsciiDoc quotation mark was, so it is
     * blanked together with the quote character beside it: before an opening mark, after a closing one.
     */
    private static void blankMark(StringBuilder text, int at) {
        char mark = text.charAt(at);
        if (mark == OPENING) {
            text.setCharAt(at, BLANK);
            text.setCharAt(at - 1, BLANK);
        } else if (mark == CLOSING) {
            text.setCharAt(at, BLANK);
            text.setCharAt(at + 1, BLANK);
        }
    }

    private record Cited(DocumentSource source, List<BibliographyEntry> bibliography) {
    }
}
