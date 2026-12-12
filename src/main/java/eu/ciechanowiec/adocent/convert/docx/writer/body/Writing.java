package eu.ciechanowiec.adocent.convert.docx.writer.body;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.convert.docx.writer.code.Highlighting;
import eu.ciechanowiec.adocent.convert.docx.writer.numbering.ListNumbers;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.PictureFiles;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.Pictures;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.TextWidth;
import java.util.Collections;
import java.util.SequencedMap;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The writing of one document: what is numbered, registered and remembered across all its blocks.
 *
 * <p>Lists are numbered on their own, in the order they are written. Bookmarks, notes and
 * relationships are numbered from one counter, in the order they are asked
 * for, starting above every relationship the reference document numbers. Whether the next paragraph
 * of body text opens a passage is remembered here too, because a heading or a block that is not a
 * paragraph opens one and the first paragraph after it closes it again, wherever both are written.
 * Whether the paragraphs written next stand inside a table is remembered here as well, and the end
 * of any table clears it, even the end of a table nested in the cell of another, so the plain
 * paragraphs written after a nested table in the same outer table are no longer set compact.
 */
public final class Writing {

    private final AtomicInteger counter;

    private final AtomicBoolean opening;

    private final AtomicBoolean tabulating;

    private final Notes notes;

    private final ListNumbers lists;

    private final SortedMap<String, Integer> hyperlinks;

    private final Resources resources;

    /**
     * Starts the writing of one document.
     *
     * @param numbered the highest number the reference document and the parts every document carries
     *                 already take
     * @param files    the files the pictures of the document are read from, which resolve the
     *                 resources the document points at against its directory
     * @param width    the width of the text, which no picture is drawn wider than
     */
    public Writing(int numbered, PictureFiles files, TextWidth width) {
        this.counter = new AtomicInteger(numbered);
        this.opening = new AtomicBoolean(true);
        this.tabulating = new AtomicBoolean(false);
        this.notes = new Notes();
        this.lists = new ListNumbers();
        this.hyperlinks = new TreeMap<>();
        this.resources = new Resources(new Pictures(files, width), Highlighting.carried());
    }

    /**
     * Numbers the next identifier of the document.
     *
     * @return the number
     */
    public int identity() {
        return this.counter.incrementAndGet();
    }

    /**
     * Numbers the relationship to one address, once for every link to it.
     *
     * @param address the address a link leads to
     * @return the number of the relationship
     */
    public int hyperlink(String address) {
        return this.hyperlinks.computeIfAbsent(address, _ -> this.identity());
    }

    /**
     * Gives every address linked to, ordered by the address, with the number of its relationship.
     *
     * @return the addresses and their numbers
     */
    public SequencedMap<String, Integer> hyperlinks() {
        return Collections.unmodifiableSequencedMap(new TreeMap<>(this.hyperlinks));
    }

    /**
     * Gives the footnotes written so far.
     *
     * @return the notes of the document
     */
    public Notes notes() {
        return this.notes;
    }

    /**
     * Gives the lists written so far.
     *
     * @return the lists of the document
     */
    @SuppressFBWarnings(
        justification = "Lists are numbered once for the whole document, so every block numbers into the same lists",
        value = "EI_EXPOSE_REP"
    )
    public ListNumbers lists() {
        return this.lists;
    }

    /**
     * Gives the pictures the document embeds.
     *
     * @return the pictures of the document
     */
    public Pictures pictures() {
        return this.resources.pictures();
    }

    /**
     * Gives the highlighting the code of the document is split into tokens with.
     *
     * @return the highlighting
     */
    public Highlighting highlighting() {
        return this.resources.highlighting();
    }

    /**
     * Tells whether the next paragraph of body text opens a passage.
     *
     * @return whether it opens one
     */
    boolean opening() {
        return this.opening.get();
    }

    /**
     * Remembers that a passage opens with the next paragraph, after a heading or a block that is not a
     * paragraph.
     */
    public void passageOpened() {
        this.opening.set(true);
    }

    /**
     * Remembers that a paragraph was written, so the next one does not open a passage.
     */
    public void paragraphWritten() {
        this.opening.set(false);
    }

    /**
     * Tells whether the paragraphs written next stand inside a table.
     *
     * @return whether they stand inside one
     */
    boolean tabulating() {
        return this.tabulating.get();
    }

    /**
     * Remembers that the cells of a table are written next.
     */
    void tableOpened() {
        this.tabulating.set(true);
    }

    /**
     * Remembers that a table was written, so the paragraphs written next stand inside none.
     */
    void tableClosed() {
        this.tabulating.set(false);
    }
}
