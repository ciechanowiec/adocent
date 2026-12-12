package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The numbering of the paragraphs of one list item.
 *
 * <p>The first paragraph written in the item carries the marker of its list. Every paragraph after
 * it, wherever in the item it stands, continues the item at the same level, numbered by the list
 * without a visible marker, so that its text lines up with the item and no second marker appears.
 */
public final class ItemNumbering {

    private final int list;

    private final int level;

    private final AtomicBoolean marked;

    /**
     * Starts the numbering of one item, whose marker no paragraph carries yet.
     *
     * @param list  the number of the list the item belongs to
     * @param level how many lists the list stands inside
     */
    public ItemNumbering(int list, int level) {
        this.list = list;
        this.level = level;
        this.marked = new AtomicBoolean(false);
    }

    /**
     * Gives how many lists the list of the item stands inside.
     *
     * @return the level of the item
     */
    public int level() {
        return this.level;
    }

    /**
     * Remembers that a block other than a paragraph, such as a table, stands where the marker would,
     * so the paragraphs after it continue the item.
     */
    public void passed() {
        this.marked.set(true);
    }

    /**
     * Writes the numbering of the next paragraph of the item, which carries the marker only when no
     * paragraph of the item has carried it yet.
     *
     * @return the numbering properties of the paragraph
     */
    public String markup() {
        int number = this.marked.getAndSet(true) ? NumberingPart.UNMARKED : this.list;
        return "<w:numPr><w:ilvl w:val=\"%d\" /><w:numId w:val=\"%d\" /></w:numPr>".formatted(this.level, number);
    }
}
