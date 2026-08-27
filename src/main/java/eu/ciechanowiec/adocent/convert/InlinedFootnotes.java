package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Every line on which a document reuses a citation footnote, rewritten to define the footnote again.
 *
 * <p>A reuse is written with an empty pair of brackets, and the DocBook route to DOCX drops the mark
 * such a reuse renders as. The reuse is therefore written back out as an anonymous footnote carrying a
 * copy of the body the footnote was defined with, which every backend renders. HTML and PDF render the
 * reuse correctly and are converted from the sources as they stand, so this rewriting is DOCX only.
 *
 * <p>A line is rewritten right to left, because a replacement shifts every column after it and only
 * the columns before it stay the columns the reuse was found at. The rewritten lines are worked out
 * once and kept by line rather than by position, so a file a document includes twice has both of its
 * copies rewritten the one way its single text asks for.
 *
 * @param rewritten the text to write in place of each line that reuses a citation footnote
 */
record InlinedFootnotes(Map<SourceLine, String> rewritten) {

    private static final String OPENING = "footnote:[";

    private static final String CLOSING = "]";

    private static final Comparator<CitedFootnote> LAST_FIRST = Comparator.comparingInt(CitedFootnote::start)
        .reversed();

    /**
     * Copies the rewritten lines so that the rewriting stays the rewriting it was worked out as.
     */
    InlinedFootnotes {
        rewritten = Map.copyOf(rewritten);
    }

    @Override
    public Map<SourceLine, String> rewritten() {
        return Map.copyOf(this.rewritten);
    }

    /**
     * Works out the rewriting one document asks for.
     *
     * @param reading the citations and footnotes of the document, read once
     * @return the rewriting of every line that reuses a citation footnote
     */
    static InlinedFootnotes of(CitationReading reading) {
        Map<String, String> bodies = defined(reading);
        return new InlinedFootnotes(
            reading.footnotes()
                .stream()
                .filter(CitedFootnote::reuse)
                .filter(footnote -> bodies.containsKey(footnote.identifier()))
                .distinct()
                .collect(Collectors.groupingBy(CitedFootnote::line))
                .entrySet()
                .stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, entry -> written(entry, bodies)))
        );
    }

    /**
     * Names every line this rewriting touches.
     *
     * @return the lines that reuse a citation footnote
     */
    Set<SourceLine> lines() {
        return this.rewritten().keySet();
    }

    /**
     * Gives one line as the conversion is to read it.
     *
     * @param line the line as the document writes it
     * @return the rewritten text where the line reuses a citation footnote, the written text otherwise
     */
    String in(SourceLine line) {
        return this.rewritten().getOrDefault(line, line.text());
    }

    /*
     * The body every citation footnote that names itself was defined with. A document that defines one
     * identifier twice reuses the body written last, which is the body a reader of the sources meets
     * last as well.
     */
    private static Map<String, String> defined(CitationReading reading) {
        return reading.citations()
            .stream()
            .filter(citation -> !citation.identifier().isEmpty())
            .collect(
                Collectors.toUnmodifiableMap(
                    CitedFootnote::identifier, CitedFootnote::body, (_, later) -> later
                )
            );
    }

    private static String written(Map.Entry<SourceLine, List<CitedFootnote>> line, Map<String, String> bodies) {
        StringBuilder built = new StringBuilder(line.getKey().text());
        line.getValue()
            .stream()
            .sorted(LAST_FIRST)
            .forEach(reuse -> built.replace(reuse.start(), ended(reuse), copied(reuse, bodies)));
        return built.toString();
    }

    private static String copied(CitedFootnote reuse, Map<String, String> bodies) {
        return OPENING + bodies.getOrDefault(reuse.identifier(), "") + CLOSING;
    }

    /*
     * The offset just past the bracket closing the macro, which is where the body ends plus that one
     * bracket.
     */
    private static int ended(CitedFootnote reuse) {
        return reuse.bodyStart() + reuse.body().length() + 1;
    }
}
