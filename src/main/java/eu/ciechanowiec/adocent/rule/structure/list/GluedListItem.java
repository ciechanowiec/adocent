package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureListMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.rule.structure.reading.SwallowedMarkup;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Rejects a list marker written on the line directly below a paragraph.
 *
 * <p>A line wrap inside a parsed item supplies no evidence of another paragraph's intended role.
 * Such wrapping is left to the source-layout rule, while explicit swallowed list markers retain
 * the structural finding below.
 *
 * <p>The first item of a list is separated from the paragraph above it by a blank line, or it stands
 * under a heading, a delimiter, a block title, a block attribute list or another item. An item glued
 * onto a paragraph opens no list, so every continuation written under it reaches the reader as a
 * literal plus sign. A marker whose preceding line already belongs to an open list is a sibling item
 * rather than a glued start, so a list written over several lines is left alone.
 */
record GluedListItem() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("GluedListItem");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        List<List<StructureLine>> readings = new StructureReading(parsed).readings();
        SwallowedMarkup swallowed = SwallowedMarkup.of(document, readings.getFirst());
        return readings.stream()
            .flatMap(lines -> over(lines, swallowed, document.language()).stream())
            .toList();
    }

    /*
     * One reading of one document, which is the document itself as readily as a cell of a table in
     * it. A marker is reported only where the parse shows the renderer swallowed it, so a marker the
     * renderer opened a list with is left alone however it was written.
     */
    private static List<Finding> over(List<StructureLine> lines, SwallowedMarkup swallowed, Language language) {
        return IntStream.range(1, lines.size())
            .filter(at -> lines.get(at).markup())
            .filter(at -> new ListMarker(lines.get(at)).opensList())
            .filter(at -> glued(lines, at))
            .filter(at -> swallowed.swallowed(lines.get(at)))
            .mapToObj(at -> finding(lines.get(at), language)).toList();
    }

    private static boolean glued(List<StructureLine> lines, int at) {
        StructureLine previous = lines.get(at - 1);
        return !previous.excluded()
            && !new ListBoundary(previous).reached()
            && new MarkerAbove(lines).clear(at - 1);
    }

    private static Finding finding(StructureLine line, Language language) {
        return Finding.at(line.written(), WordingCatalog.carried().text(StructureListMessage.GLUED_ITEM, language));
    }
}
