package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * How far in the reading of a document stands among its sections, counted as the sections are read,
 * one after another.
 *
 * <p>A section opens one level further in than the place it opens at, and once it is read the place
 * returns to one level outside it. A bibliography opens at the outermost place, whatever it stands
 * in, so once it is read the place stands one level outside the outermost, and the sections read
 * after it stand one level further out than the source nests them, until a section that encloses
 * the bibliography is left. This is how the raw archive the corrections expect counts the levels of
 * headings. A heading never stands further out than the first level.
 */
final class Outline {

    private static final int OUTSIDE = 0;

    private static final int OUTERMOST = 1;

    private final AtomicInteger place;

    /**
     * Starts the reading of a document outside every section.
     */
    Outline() {
        this.place = new AtomicInteger(OUTSIDE);
    }

    /**
     * Opens a section one level further in than the place the reading stands at.
     *
     * @return the level of the section
     */
    int entered() {
        return this.place.incrementAndGet();
    }

    /**
     * Opens a section at the outermost place, whatever the reading stands in.
     *
     * @return the level of the section
     */
    int restarted() {
        this.place.set(OUTSIDE);
        return this.place.get();
    }

    /**
     * Closes a section once it is read, so the reading stands one level outside it.
     *
     * @param level the level of the section
     */
    void left(int level) {
        this.place.set(level - 1);
    }

    /**
     * Gives the level of the heading of a section, which stands no further out than the first level.
     *
     * @param level the level of the section
     * @return the level of its heading
     */
    static int heading(int level) {
        return Math.max(level, OUTERMOST);
    }
}
