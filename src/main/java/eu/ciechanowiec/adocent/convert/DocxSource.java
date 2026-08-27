package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The AsciiDoc a DOCX conversion reads, which is the document with its citation apparatus flattened.
 *
 * <p>Two things the document writes for a reader survive the HTML and the PDF backends and are lost on
 * the route DOCX is converted over. A footnote reuse loses the mark it renders as, and a reference
 * loses the label its bibliography entry declares. Both are written out in full here, so the DOCX
 * conversion hands the backend a document that asks it to resolve nothing.
 *
 * <p>The flattening is derived rather than written anywhere: nothing is left in the project of the
 * author, and the sources on disk stay the sources the author wrote. It is also derived from the very
 * reading the citation rules make, so a conversion and a lint can never disagree about what a citation
 * of this document is.
 *
 * @param document the parsed document to convert
 */
record DocxSource(Document document) {

    private static final String SEPARATOR = "\n";

    /**
     * Gives the document as the DOCX conversion is to read it.
     *
     * @return the expanded sources with every footnote reuse and every citation reference written out
     */
    String prepared() {
        CitationReading reading = new CitationReading(this.document());
        InlinedFootnotes inlined = InlinedFootnotes.of(reading);
        LabelledReferences labelled = LabelledReferences.of(
            this.document().markup().bibliography(), cited(reading, inlined)
        );
        return this.document()
            .source()
            .lines()
            .stream()
            .map(line -> labelled.in(line, inlined.in(line)))
            .collect(Collectors.joining(SEPARATOR, "", SEPARATOR));
    }

    /*
     * A citation line is a line the document either cites a source on or repeats a citation on, which
     * together are the lines the apparatus of the document points at its bibliography from.
     */
    private static Set<SourceLine> cited(CitationReading reading, InlinedFootnotes inlined) {
        return Stream.concat(
            reading.citations().stream().map(CitedFootnote::line), inlined.lines().stream()
        ).collect(Collectors.toUnmodifiableSet());
    }
}
