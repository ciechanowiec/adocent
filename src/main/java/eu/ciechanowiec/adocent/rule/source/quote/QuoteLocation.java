package eu.ciechanowiec.adocent.rule.source.quote;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.message.SourceLocatorMessage;
import eu.ciechanowiec.adocent.rule.source.locator.LineAddress;
import eu.ciechanowiec.adocent.rule.source.locator.LocatorFault;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.mail.MailAddress;
import eu.ciechanowiec.adocent.rule.source.mail.MailMessages;
import eu.ciechanowiec.adocent.rule.source.pdf.PageAddress;
import eu.ciechanowiec.adocent.rule.source.pdf.SourcePages;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import eu.ciechanowiec.adocent.rule.source.search.SourceLines;
import eu.ciechanowiec.adocent.rule.source.section.SectionAddress;
import eu.ciechanowiec.adocent.rule.source.section.SourceSections;
import eu.ciechanowiec.adocent.rule.source.workbook.SheetAddress;
import eu.ciechanowiec.adocent.rule.source.workbook.WorkbookCells;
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
public record QuoteLocation(CitedItem item, String path, Path file) {

    private static final String LAST_LETTERS = SheetAddress.letters(SheetAddress.LAST_COLUMN);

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
            ).flatMap(this::placed);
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
            ).flatMap(this::placed);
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
    private Optional<Worded> unlocated(WorkbookCells cells, String quote, SheetAddress address) {
        String written = this.item().locator().orElseThrow().strip();
        List<Integer> sheets = cells.matching(address.sheet());
        return Optional.of(sheets)
            .filter(List::isEmpty)
            .map(_ -> this.sheetless(cells, written))
            .or(
                () -> Optional.of(address)
                    .filter(named -> !named.within())
                    .map(
                        _ -> Worded.of(
                            SourceLocatorMessage.CELLS_BEYOND, written, this.path(), SheetAddress.LAST_ROW,
                            LAST_LETTERS
                        )
                    )
            ).or(() -> this.misplaced(cells, quote, address, sheets));
    }

    private Worded sheetless(WorkbookCells cells, String written) {
        List<Worded> names = cells.sheets().stream().map("\"%s\""::formatted).map(Worded::fixed).toList();
        return names.isEmpty() ? Worded.of(SourceLocatorMessage.WORKSHEET_EMPTY, written, this.path())
            : Worded.of(SourceLocatorMessage.WORKSHEET_NONE, written, this.path(), Worded.listed(names));
    }

    /*
     * A name fitting several sheets in another letter case leads to none of them in particular, so
     * it is not measured.
     */
    private Optional<Worded> misplaced(
        WorkbookCells cells, String quote, SheetAddress address, List<Integer> sheets
    ) {
        String written = this.item().locator().orElseThrow().strip();
        return Optional.of(sheets)
            .filter(found -> found.size() == 1 && !quote.isEmpty())
            .filter(found -> !cells.carries(found.getFirst(), address, quote))
            .map(_ -> cells.places(quote, address.cell()))
            .map(
                places -> places.isEmpty() ? Worded.of(SourceLocatorMessage.CELLS_SCATTERED, written, this.path())
                    : Worded.of(SourceLocatorMessage.CELLS_ELSEWHERE, written, this.path(), Worded.listed(places))
            );
    }

    private Optional<Worded> problem(SourceLines lines, String quote, LineAddress address) {
        String written = this.item().locator().orElseThrow().strip();
        if (!address.within(lines.count())) {
            SourceLocatorMessage beyond = lines.count() == 1 ? SourceLocatorMessage.LINES_BEYOND_ONE
                : SourceLocatorMessage.LINES_BEYOND;
            return Optional.of(Worded.of(beyond, written, this.path(), lines.count()));
        }
        return Optional.of(address)
            .filter(named -> !lines.carries(quote, named))
            .map(_ -> lines.occurrences(quote))
            .filter(found -> !found.isEmpty())
            .map(
                found -> Worded.of(
                    SourceLocatorMessage.LINES_ELSEWHERE, written, this.path(),
                    Worded.listed(found.stream().map(LineAddress::described).toList())
                )
            );
    }

    private Optional<LocatorFault> placed(Worded message) {
        String written = this.item().locator().orElseThrow();
        int leading = written.length() - written.stripLeading().length();
        return this.item()
            .locatorOffset()
            .map(offset -> new LocatorFault(offset + leading, written.strip().length(), message));
    }
}
