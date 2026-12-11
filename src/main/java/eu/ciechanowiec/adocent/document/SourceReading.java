package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.bibliography.Bibliography;
import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.prose.AttributeText;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.document.tree.SourceRecords;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import java.util.List;
import java.util.Optional;

/**
 * What the model is built with, read out of the sources before the model itself.
 *
 * <p>The bibliography records and entries are read once, before the model, because both the markup
 * structure and the sweep of inline markup read them.
 *
 * @param context      what every piece of prose is built with
 * @param records      the native bibliography ownership of the parse
 * @param bibliography the bibliography entries the sources declare
 */
record SourceReading(ProseContext context, List<SourceRecord> records, List<BibliographyEntry> bibliography) {

    SourceReading {
        records = List.copyOf(records);
        bibliography = List.copyOf(bibliography);
    }

    /**
     * Reads the bibliography of one parse.
     *
     * @param source   the expanded sources
     * @param parsed   the parse of those sources
     * @param language the language the document is read in
     * @return the reading, with the prose context built from it
     */
    static SourceReading of(DocumentSource source, ParsedMarkup parsed, Language language) {
        List<SourceRecord> records = new SourceRecords(source, parsed.root()).all();
        List<BibliographyEntry> bibliography = new Bibliography(source, Optional.of(records)).all();
        ProseContext context = new ProseContext(new NodeSpan(source), new AttributeText(parsed.attributes()), language);
        return new SourceReading(context, records, bibliography);
    }
}
