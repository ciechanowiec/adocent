package eu.ciechanowiec.adocent.document.engine;

/**
 * A place on the pages: the pages filled before it and the room in use on the page it is on.
 *
 * @param full the pages filled before it
 * @param used the room in use on its page, in points
 */
record PageMark(int full, double used) {

    PageMark after(double height) {
        double total = this.used() + height;
        int filled = (int) Math.floor(total / PageFlow.PAGE);
        return new PageMark(this.full() + filled, total - filled * PageFlow.PAGE);
    }

    PageMark broken() {
        return this.used() > 0 ? new PageMark(this.full() + 1, 0) : this;
    }
}
