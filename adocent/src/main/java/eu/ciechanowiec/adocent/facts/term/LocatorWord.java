package eu.ciechanowiec.adocent.facts.term;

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
    CELL("locator.cell"),

    /**
     * Statutory article.
     */
    ARTICLE("locator.article"),

    /**
     * Statutory paragraph marked with the section sign.
     */
    PARAGRAPH("locator.paragraph"),

    /**
     * A numbered statutory subsection.
     */
    SUBPARAGRAPH("locator.subparagraph"),

    /**
     * A numbered point.
     */
    POINT("locator.point"),

    /**
     * An explicitly labeled subpoint.
     */
    SUBPOINT("locator.subpoint"),

    /**
     * A lettered provision.
     */
    LETTER("locator.letter"),

    /**
     * A counted dash in a statutory list.
     */
    DASH("locator.dash"),

    /**
     * A numbered sentence within a provision.
     */
    SENTENCE("locator.sentence");

    private final String id;

    LocatorWord(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
