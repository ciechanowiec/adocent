package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceRecord;
import java.util.List;
import java.util.Optional;

/**
 * What the model is built with, read out of the sources before the model itself.
 *
 * <p>Every sentence of the model carries its author wording, and the author wording leaves the
 * bibliography metadata out, so the bibliography records and entries are read first and the author
 * wording is read from them. The prose of the model is then built with that wording at hand.
 *
 * @param context      what every piece of prose is built with, the author wording among it
 * @param records      the native bibliography ownership of the parse
 * @param bibliography the bibliography entries the sources declare
 */
record SourceReading(ProseContext context, List<SourceRecord> records, List<BibliographyEntry> bibliography) {

    SourceReading {
        records = List.copyOf(records);
        bibliography = List.copyOf(bibliography);
    }

    /**
     * Reads the bibliography and the author wording of one parse.
     *
     * @param source   the expanded sources
     * @param parsed   the parse of those sources
     * @param language the language the document is read in
     * @return the reading, with the prose context built from it
     */
    static SourceReading of(DocumentSource source, ParsedMarkup parsed, Language language) {
        List<SourceRecord> records = new SourceRecords(source, parsed.root()).all();
        List<BibliographyEntry> bibliography = new Bibliography(source, Optional.of(records)).all();
        ProseContext context = new ProseContext(
            new NodeSpan(source), new AttributeText(parsed.attributes()), language,
            ProseWording.of(new AuthorWording(source, records, bibliography))
        );
        return new SourceReading(context, records, bibliography);
    }
}
