package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a locator that does not lead to the quote of an archived text file, workbook, stored
 * message, page-described document or editable document.
 *
 * <p>The locator is what takes the reader to the quote, and in a file read as text it names lines.
 * A quote the file carries on other lines than the ones named is support the reader does not find
 * where they are sent, and a locator naming lines the file does not have sends them nowhere. A quote
 * the file does not carry at all is the concern of the rule about the quote, and a locator that is
 * not a line address of the file is not read. Polish and European Union acts instead require a
 * statutory locator whose complete scope can be established from the archived source structure.
 *
 * @param evidence the quotes of a document searched for in their sources, gathered once each
 */
record QuoteLocated(ProjectEvidence evidence) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return SourceReading.rule("QuoteLocated");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return this.evidence()
            .quotes(parsed)
            .stream()
            .map(check -> check.misplaced(parsed.document().language()))
            .flatMap(Optional::stream)
            .toList();
    }
}
