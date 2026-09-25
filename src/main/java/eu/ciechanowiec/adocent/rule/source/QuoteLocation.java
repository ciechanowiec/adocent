package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.CitedItem;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Where a quote found in an archived text file, workbook, stored message, page-described document or
 * editable document stands, measured against where its locator says.
 *
 * <p>The quote is already known to be in the file. What is asked here is only whether the lines or
 * the cells the locator names carry it whole: a quote that is in the file somewhere else is support
 * the reader does not find where they were sent, and a locator naming lines or a sheet the file does
 * not have sends the reader nowhere. A locator that is not a line address of a text file or a sheet
 * address of a workbook is not asked about, and neither is one naming a sheet whose name, read
 * without regard to case, fits several sheets. In a stored message the locator names one message of
 * the thread by its sender and timestamp, and the message it names must carry the quote. In a
 * page-described document whose text layer was read it names pages, counted or printed, and in a
 * word-processed document or an open-format text it names a section by the name or the typed number
 * of its heading.
 *
 * @param item the source item carrying the quote and its locator
 * @param path the archive path of the source, as the entry writes it
 * @param file the archived file
 */
record QuoteLocation(CitedItem item, String path, Path file) {

    private static final String AND = " and ";

    private static final String COMMA = ", ";

    private static final String LAST_LETTERS = SheetAddress.letters(SheetAddress.LAST_COLUMN);

    private static final String CELLS = "The quote is not in the cells the locator \"%s\" names in \"%s\", ";

    /**
     * Measures the quote of the item against the lines of the file.
     *
     * @param lines the lines of the archived file
     * @param quote the quote, collapsed as the lines are
     * @return what is wrong with the locator, absent when it leads to the quote or is not a line address
     */
    Optional<LocatorFault> fault(SourceLines lines, String quote) {
        return this.address()
            .flatMap(address -> this.problem(lines, quote, address))
            .flatMap(this::placed);
    }

    /**
     * Measures the quote of the item against the cells of a workbook.
     *
     * @param cells the cells of the archived workbook
     * @param quote the quote, collapsed as the cells are
     * @return what is wrong with the locator, absent when it leads to the quote or is not read
     */
    Optional<LocatorFault> fault(WorkbookCells cells, String quote) {
        return this.sheet()
            .flatMap(address -> this.unlocated(cells, quote, address))
            .flatMap(this::placed);
    }

    /**
     * Measures the quote of the item against the messages of a stored message.
     *
     * @param messages the messages of the archived file
     * @param quote    the quote, collapsed as the messages are
     * @return what is wrong with the locator, absent when it leads to the quote or is not read
     */
    Optional<LocatorFault> fault(MailMessages messages, String quote) {
        return this.message()
            .flatMap(
                address -> messages.fault(address, quote, this.item().locator().orElseThrow().strip(), this.path())
            )
            .flatMap(this::placed);
    }

    /**
     * Measures the quote of the item against the pages of a page-described document.
     *
     * @param pages the pages of the archived document
     * @param quote the quote, collapsed as the pages are
     * @return what is wrong with the locator, absent when it leads to the quote or is not read
     */
    Optional<LocatorFault> fault(SourcePages pages, String quote) {
        return this.page()
            .flatMap(address -> pages.fault(address, quote, this.item().locator().orElseThrow().strip(), this.path()))
            .flatMap(this::placed);
    }

    /**
     * Measures the quote of the item against the sections of an editable document.
     *
     * @param sections the sections of the archived document
     * @param quote    the quote, collapsed as the sections are
     * @return what is wrong with the locator, absent when it leads to the quote or is not assessed
     */
    Optional<LocatorFault> fault(SourceSections sections, String quote) {
        return this.section()
            .flatMap(
                address -> sections.fault(address, quote, this.item().locator().orElseThrow().strip(), this.path())
            )
            .flatMap(this::placed);
    }

    /**
     * Reads the locator of the item as a section address of an editable document.
     *
     * @return the address, absent when the file is not read by its sections or the locator is not a
     *         section address of it
     */
    Optional<SectionAddress> section() {
        List<String> names = List.of(this.path(), this.file().getFileName().toString());
        return Optional.of(this.file())
            .filter(SourceSections::headed)
            .flatMap(_ -> this.item().locator())
            .flatMap(written -> SectionAddress.read(written, names));
    }

    /**
     * Reads the locator of the item as a page address of a page-described document.
     *
     * @return the address, absent when the file is not a page-described document or the locator is not
     *         a page address of it
     */
    Optional<PageAddress> page() {
        List<String> names = List.of(this.path(), this.file().getFileName().toString());
        return Optional.of(ArchiveKind.of(this.file()))
            .filter(ArchiveKind.PORTABLE_DOCUMENT::equals)
            .flatMap(_ -> this.item().locator())
            .flatMap(written -> PageAddress.read(written, names));
    }

    /**
     * Reads the locator of the item as a message address of a stored message.
     *
     * @return the address, absent when the file is not a stored message or the locator is not a
     *         message address
     */
    Optional<MailAddress> message() {
        return Optional.of(ArchiveKind.of(this.file()))
            .filter(ArchiveKind.MAIL::equals)
            .flatMap(_ -> this.item().locator())
            .flatMap(MailAddress::read);
    }

    /**
     * Reads the locator of the item as a line address of the file.
     *
     * @return the address, absent when the locator is not a line address of this file
     */
    Optional<LineAddress> address() {
        List<String> names = List.of(this.path(), this.file().getFileName().toString());
        return this.item().locator().flatMap(written -> LineAddress.read(written, names));
    }

    /**
     * Reads the locator of the item as a sheet address of the workbook.
     *
     * @return the address, absent when the file is not a workbook or the locator is not a sheet address
     */
    Optional<SheetAddress> sheet() {
        return Optional.of(this.file())
            .filter(WorkbookCells::gridded)
            .flatMap(_ -> this.item().locator())
            .flatMap(SheetAddress::read);
    }

    /*
     * A sheet the workbook does not have is named first, since no rows or cells can be read without
     * one, and then rows or a cell outside the grid of every workbook.
     */
    private Optional<String> unlocated(WorkbookCells cells, String quote, SheetAddress address) {
        String written = this.item().locator().orElseThrow().strip();
        List<Integer> sheets = cells.matching(address.sheet());
        return Optional.of(sheets)
            .filter(List::isEmpty)
            .map(_ -> this.sheetless(cells, written))
            .or(
                () -> Optional.of(address)
                    .filter(named -> !named.within())
                    .map(
                        _ -> ("The locator \"%s\" names no cells of \"%s\", "
                            + "whose rows run from 1 to %d and whose columns run from A to %s").formatted(
                                written, this.path(), SheetAddress.LAST_ROW, LAST_LETTERS
                            )
                    )
            )
            .or(() -> this.misplaced(cells, quote, address, sheets));
    }

    private String sheetless(WorkbookCells cells, String written) {
        List<String> names = cells.sheets().stream().map("\"%s\""::formatted).toList();
        String listed = names.isEmpty() ? "which has no worksheets" : "whose worksheets are " + listed(names);
        return "The locator \"%s\" names no worksheet of \"%s\", %s".formatted(written, this.path(), listed);
    }

    /*
     * A name fitting several sheets in another letter case leads to none of them in particular, so
     * it is not measured.
     */
    private Optional<String> misplaced(
        WorkbookCells cells, String quote, SheetAddress address, List<Integer> sheets
    ) {
        String written = this.item().locator().orElseThrow().strip();
        return Optional.of(sheets)
            .filter(found -> found.size() == 1 && !quote.isEmpty())
            .filter(found -> !cells.carries(found.getFirst(), address, quote))
            .map(_ -> cells.places(quote, address.cell()))
            .map(
                places -> places.isEmpty()
                    ? (CELLS + "and no cells of one sheet carry it whole").formatted(written, this.path())
                    : (CELLS + "but in %s").formatted(written, this.path(), listed(places))
            );
    }

    private Optional<String> problem(SourceLines lines, String quote, LineAddress address) {
        String written = this.item().locator().orElseThrow().strip();
        if (!address.within(lines.count())) {
            String unit = lines.count() == 1 ? "line" : "lines";
            return Optional.of(
                "The locator \"%s\" names no lines of \"%s\", which has %d %s"
                    .formatted(written, this.path(), lines.count(), unit)
            );
        }
        return Optional.of(address)
            .filter(named -> !lines.carries(quote, named))
            .map(_ -> lines.occurrences(quote))
            .filter(found -> !found.isEmpty())
            .map(
                found -> "The quote is not on the lines the locator \"%s\" names in \"%s\", but on %s"
                    .formatted(written, this.path(), listed(found.stream().map(LineAddress::described).toList()))
            );
    }

    private Optional<LocatorFault> placed(String message) {
        String written = this.item().locator().orElseThrow();
        int leading = written.length() - written.stripLeading().length();
        return this.item()
            .locatorOffset()
            .map(offset -> new LocatorFault(offset + leading, written.strip().length(), message));
    }

    /**
     * Joins the places or messages a finding names the way a sentence lists them.
     *
     * @param described each place or message, as the finding names it
     * @return the first ones separated by commas and the last one by {@code and}
     */
    static String listed(List<String> described) {
        return described.size() == 1
            ? described.getFirst()
            : String.join(COMMA, described.subList(0, described.size() - 1)) + AND + described.getLast();
    }
}
