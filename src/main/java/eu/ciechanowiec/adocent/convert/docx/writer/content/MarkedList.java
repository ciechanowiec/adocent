package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.ItemNumbering;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.ListMarker;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A list whose items are bulleted or numbered.
 *
 * <p>The list is numbered once it is written, before anything its items hold, and stands one level
 * further in than the list item it is written in. Its items are written one after another, each
 * numbered by itself. The list is not a paragraph, so it opens a passage and the paragraph after it
 * is a first paragraph.
 *
 * @param marker how the items of the list are marked
 * @param items  the items of the list
 */
public record MarkedList(ListMarker marker, List<ListItem> items) implements Block {

    /**
     * Copies the items so that the list holds what it was given and nothing reaches them after.
     */
    public MarkedList {
        items = List.copyOf(items);
    }

    @Override
    public void written(Body body) {
        int number = body.writing().lists().added(this.marker());
        int level = body.look().level();
        this.items().forEach(item -> item.written(body.numbered(new ItemNumbering(number, level))));
        body.writing().passageOpened();
    }

    @Override
    public String text() {
        return this.items().stream().map(ListItem::text).collect(Collectors.joining());
    }
}
