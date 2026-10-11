package eu.ciechanowiec.adocent.facts;

/**
 * Stable identities in the locator word group.
 */
public enum LocatorWord implements FixedWording {

    /**
     * {@code line}.
     */
    LINE("locator.line"),

    /**
     * {@code lines}.
     */
    LINES("locator.lines"),

    /**
     * {@code page}.
     */
    PAGE("locator.page"),

    /**
     * {@code pages}.
     */
    PAGES("locator.pages"),

    /**
     * {@code section}.
     */
    SECTION("locator.section"),

    /**
     * {@code sheet}.
     */
    SHEET("locator.sheet"),

    /**
     * {@code row}.
     */
    ROW("locator.row"),

    /**
     * {@code rows}.
     */
    ROWS("locator.rows"),

    /**
     * {@code cell}.
     */
    CELL("locator.cell");

    private final String id;

    LocatorWord(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
