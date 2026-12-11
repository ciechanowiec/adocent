package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the source rules raise about a locator of lines, cells, pages or sections.
 */
public enum SourceLocatorMessage implements FindingWording {

    /**
     * A line locator past the end of a file of one line.
     */
    LINES_BEYOND_ONE("message.source.quoteLocated.beyondLine"),

    /**
     * A line locator past the end of the file, with its line count.
     */
    LINES_BEYOND("message.source.quoteLocated.beyondLines"),

    /**
     * A quote standing on other lines than the locator names, with those lines.
     */
    LINES_ELSEWHERE("message.source.quoteLocated.lines"),

    /**
     * A cell locator outside the grid a workbook can hold.
     */
    CELLS_BEYOND("message.source.quoteLocated.beyondCells"),

    /**
     * A locator naming a worksheet the workbook lacks, with its worksheets.
     */
    WORKSHEET_NONE("message.source.quoteLocated.worksheet"),

    /**
     * A locator naming a worksheet of a workbook without worksheets.
     */
    WORKSHEET_EMPTY("message.source.quoteLocated.noWorksheet"),

    /**
     * A quote absent from the named cells and from the cells of any one sheet.
     */
    CELLS_SCATTERED("message.source.quoteLocated.cellsNowhere"),

    /**
     * A quote standing in other cells than the locator names, with those cells.
     */
    CELLS_ELSEWHERE("message.source.quoteLocated.cells"),

    /**
     * A page locator past the end of a file of one page.
     */
    PAGES_BEYOND_ONE("message.source.quoteLocated.beyondPage"),

    /**
     * A page locator past the end of the file, with its page count.
     */
    PAGES_BEYOND("message.source.quoteLocated.beyondPages"),

    /**
     * The addition that the pages of the quote print no number the locator names.
     */
    PAGES_UNPRINTED("message.source.quoteLocated.unprinted"),

    /**
     * A quote standing on other pages than the locator names, with those pages.
     */
    PAGES_ELSEWHERE("message.source.quoteLocated.pages"),

    /**
     * A quote absent from the named section and from any one section.
     */
    SECTION_SCATTERED("message.source.quoteLocated.sectionNowhere"),

    /**
     * A quote standing in other sections than the locator names, with those sections.
     */
    SECTION_ELSEWHERE("message.source.quoteLocated.section"),

    /**
     * A locator naming a section the file neither has nor mentions.
     */
    SECTION_NONE("message.source.quoteLocated.noSection");

    private final String id;

    SourceLocatorMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
