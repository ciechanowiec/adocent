package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Heading;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements that divide a document into sections.
 *
 * <p>A section, and every element that stands in the place of one, is read as its heading followed
 * by what it holds, so the document reads as one sequence of headings and blocks whatever the
 * sections are nested in. The heading takes the level the section stands at, as the outline of the
 * reading counts it. A part stands outside
 * that count, at level zero, so the chapters it holds stand where they would without it. The
 * elements that only frame matter, such as a colophon, a dedication or the introduction of a part,
 * are read as what they hold, without their titles.
 */
@UtilityClass
final class SectionElements {

    private static final String TITLE = "title";

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement section = SectionElements::section;
        BlockElement framing = (element, reading) -> reading.blocks(element);
        return Map.ofEntries(
            Map.entry("section", section),
            Map.entry("simplesect", section),
            Map.entry("chapter", section),
            Map.entry("appendix", section),
            Map.entry("preface", section),
            Map.entry("glossary", section),
            Map.entry("part", SectionElements::part),
            Map.entry("partintro", framing),
            Map.entry("colophon", framing),
            Map.entry("dedication", framing),
            Map.entry("acknowledgements", framing),
            Map.entry("index", framing)
        );
    }

    private static List<Block> section(Element element, Reading reading) {
        int level = reading.outline().entered();
        Heading heading = new Heading(Outline.heading(level), Nodes.identity(element), title(element, reading));
        List<Block> blocks = headed(heading, element, reading);
        reading.outline().left(level);
        return blocks;
    }

    private static List<Block> part(Element element, Reading reading) {
        return headed(new Heading(0, Nodes.identity(element), title(element, reading)), element, reading);
    }

    private static List<Block> headed(Heading heading, Element element, Reading reading) {
        List<Block> blocks = new ArrayList<>();
        blocks.add(heading);
        blocks.addAll(reading.blocks(element));
        return blocks;
    }

    private static Inlines title(Element element, Reading reading) {
        return Nodes.child(element, TITLE).map(title -> reading.inlines(title).trimmed()).orElseGet(Inlines::empty);
    }
}
