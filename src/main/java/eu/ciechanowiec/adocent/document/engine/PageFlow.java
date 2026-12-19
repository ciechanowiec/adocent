package eu.ciechanowiec.adocent.document.engine;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/*
 * The pages blocks fill when they are set one after another, the way the converter sets them.
 *
 * A block that flows, such as a paragraph or a long listing, runs on from the foot of one page to the
 * head of the next. A block that is kept together, such as a picture or a framed block short enough
 * to fit on one page, moves whole to the next page when it does not fit on what is left of the
 * current one, and leaves that rest empty. A heading moves with the lines that follow it, and a page
 * break leaves the rest of the current page empty.
 */
final class PageFlow {

    /*
     * The height of the text area of an A4 page under the bundled theme, in points.
     */
    static final double PAGE = 757.6;

    /*
     * The lines a heading needs below it on the same page before the converter lets it stay there.
     */
    private static final double FOLLOWING = 2 * PageLayout.LINE;

    private final AtomicReference<PageMark> place;

    PageFlow() {
        this.place = new AtomicReference<>(new PageMark(0, 0));
    }

    void flowing(double height) {
        this.place.set(this.now().after(height));
    }

    void kept(double height) {
        if (this.overruns(height) && height <= PAGE) {
            this.broken();
        }
        this.flowing(height);
    }

    void headed(double height) {
        if (this.overruns(height + FOLLOWING)) {
            this.broken();
        }
        this.flowing(height);
    }

    void broken() {
        this.place.set(this.now().broken());
    }

    /*
     * Where the next block would start, so that what is set from there on can be kept together later.
     */
    PageMark mark() {
        return this.now();
    }

    /*
     * Moves what was set since the mark to the head of the next page when it ran on from one page to
     * the next but would fit on one page by itself.
     */
    void keptSince(PageMark mark) {
        PageMark now = this.now();
        double height = (now.full() - mark.full()) * PAGE + now.used() - mark.used();
        if (now.full() > mark.full() && mark.used() > 0 && height <= PAGE) {
            this.place.set(mark.broken().after(height));
        }
    }

    /*
     * The pages filled, with the part of the last page in use as a fraction of a page.
     */
    double pages() {
        PageMark now = this.now();
        return now.full() + now.used() / PAGE;
    }

    private PageMark now() {
        return Objects.requireNonNull(this.place.get());
    }

    private boolean overruns(double height) {
        PageMark now = this.now();
        return now.used() > 0 && now.used() + height > PAGE;
    }
}
