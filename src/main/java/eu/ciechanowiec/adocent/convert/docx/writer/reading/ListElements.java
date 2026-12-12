package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.content.ListItem;
import eu.ciechanowiec.adocent.convert.docx.writer.content.MarkedList;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.BulletMarker;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.ListMarker;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.NumberMarker;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements of bulleted and numbered lists.
 *
 * <p>A numbered list counts in the numeration it names, from the number it starts at, and goes on
 * counting where no other list stopped, whatever continuation it asks for. A bulleted list is
 * bulleted alike whatever mark it asks for. A list whose spacing is compact reads the paragraphs that
 * stand directly in its items as paragraphs without paragraph semantics. A titled list is kept
 * together with its title under its identifier, while an untitled list and every item carry no
 * identifier.
 */
@UtilityClass
final class ListElements {

    private static final Set<String> ITEMS = Set.of("listitem");

    private static final String COMPACT = "compact";

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        return Map.ofEntries(
            Map.entry(
                "orderedlist", (element, reading) -> listed(
                    element, reading, NumberMarker.of(
                        Nodes.attribute(element, "numeration"), Nodes.attribute(element, "startingnumber")
                    )
                )
            ),
            Map.entry("itemizedlist", (element, reading) -> listed(element, reading, new BulletMarker()))
        );
    }

    private static List<Block> listed(Element element, Reading reading, ListMarker marker) {
        boolean compact = Nodes.attribute(element, "spacing").filter(COMPACT::equals).isPresent();
        List<ListItem> items = Members.of(element, ITEMS).stream().map(item -> item(item, reading, compact)).toList();
        return List.of(Titles.framed(element, reading, new MarkedList(marker, items)));
    }

    private static ListItem item(Element item, Reading reading, boolean compact) {
        List<Block> blocks = reading.blocks(item);
        return new ListItem(compact ? blocks.stream().map(ListElements::compacted).toList() : blocks);
    }

    private static Block compacted(Block block) {
        return block instanceof Paragraph paragraph ? new Paragraph(paragraph.content(), true) : block;
    }
}
