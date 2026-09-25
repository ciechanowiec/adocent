package eu.ciechanowiec.adocent.rule.source;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The cells of an archived workbook that a locator names.
 *
 * <p>A locator is read as a sheet address only when it is written in one of the exact forms the
 * guideline's "a sheet and row for a workbook" takes here, with the sheet always named: {@code sheet
 * NAME, row N}, {@code sheet NAME, rows N-M} or {@code sheet NAME, cell A1}, or their Polish
 * equivalents {@code arkusz NAME, wiersz N}, {@code arkusz NAME, wiersze N-M} or {@code arkusz NAME,
 * komórka A1}. The name is everything between the first word and the last comma, so a name may hold
 * spaces and commas of its own, but it is written bare: a name opening or closing with a quotation
 * mark, an apostrophe, a backtick or a space is not read. Column letters are capitals. Every other
 * locator is not read at all, so an author who addresses a workbook some other way is never asked
 * for this form.
 *
 * <p>A number too long to be a row or a column of any sheet is kept as the largest number there is,
 * which is past the grid of every workbook.
 *
 * @param sheet   the name of the sheet as the locator writes it
 * @param rows    the rows the locator names
 * @param columns the columns the locator names, every column of the grid when it names rows
 */
record SheetAddress(String sheet, GridStretch rows, GridStretch columns) {

    /**
     * The last row of the grid of both workbook formats.
     */
    static final int LAST_ROW = 1_048_576;

    /**
     * The last column of the grid of both workbook formats, the one named XFD.
     */
    static final int LAST_COLUMN = 16_384;

    /*
     * A name starts and ends with a character that is neither a space nor a quotation mark, so a
     * name written in quotes, in backticks or with spaces around it is not read.
     */
    private static final String NAME = "(?<sheet>[^\\s\"'`](?:.*[^\\s\"'`])?), ";

    private static final String CELL = "(?<column>[A-Z]+)(?<at>[0-9]+)";

    private static final List<Pattern> FORMS = List.of(
        Pattern.compile(
            "^sheet " + NAME + "(?:row (?<row>[0-9]+)|rows (?<from>[0-9]+)-(?<to>[0-9]+)|cell " + CELL + ")$"
        ),
        Pattern.compile(
            "^arkusz " + NAME
                + "(?:wiersz (?<row>[0-9]+)|wiersze (?<from>[0-9]+)-(?<to>[0-9]+)|komórka " + CELL + ")$"
        )
    );

    private static final GridStretch EVERY_COLUMN = new GridStretch(1, LAST_COLUMN);

    private static final BigInteger LARGEST = BigInteger.valueOf(Integer.MAX_VALUE);

    private static final int LETTERS = 26;

    private static final int BEYOND = LAST_COLUMN + 1;

    /**
     * Reads the sheet address a locator writes.
     *
     * @param locator the locator as it was written
     * @return the address, absent when the locator is not written as one
     */
    static Optional<SheetAddress> read(String locator) {
        String written = locator.strip();
        return FORMS.stream()
            .map(form -> form.matcher(written))
            .filter(Matcher::matches)
            .findFirst()
            .map(SheetAddress::of);
    }

    /**
     * Gives the number of the column a run of capital letters names, A being 1 and XFD the last.
     *
     * @param letters the letters, A to Z only
     * @return the number of the column, or one past the last column when the letters run past it
     */
    static int column(CharSequence letters) {
        return Math.toIntExact(
            letters.chars()
                .mapToLong(letter -> letter - 'A' + 1L)
                .reduce(0L, (named, digit) -> Math.min(named * LETTERS + digit, BEYOND))
        );
    }

    /**
     * Gives the letters that name a column, the way a sheet heads it.
     *
     * @param column the number of the column, from 1
     * @return the letters, A for the first column
     */
    static String letters(int column) {
        StringBuilder written = new StringBuilder();
        int left = column;
        while (left > 0) {
            written.insert(0, (char) ('A' + (left - 1) % LETTERS));
            left = (left - 1) / LETTERS;
        }
        return written.toString();
    }

    /**
     * Says whether the address names cells the grid has.
     *
     * @return whether the rows run forward from the first row to at most the last row of the grid, and
     *         the columns lie within the grid
     */
    boolean within() {
        return this.rows().first() >= 1
            && this.rows().first() <= this.rows().last()
            && this.rows().last() <= LAST_ROW
            && this.columns().last() <= LAST_COLUMN;
    }

    /**
     * Says whether the address names one cell rather than rows.
     *
     * @return whether it names a single column
     */
    boolean cell() {
        return this.columns().first() == this.columns().last();
    }

    private static SheetAddress of(Matcher match) {
        String sheet = match.group("sheet");
        return Optional.ofNullable(match.group("column"))
            .map(
                column -> new SheetAddress(
                    sheet, GridStretch.of(number(match.group("at"))), GridStretch.of(column(column))
                )
            )
            .or(() -> Optional.ofNullable(match.group("row")).map(row -> rows(sheet, row, row)))
            .orElseGet(() -> rows(sheet, match.group("from"), match.group("to")));
    }

    private static SheetAddress rows(String sheet, String first, String last) {
        return new SheetAddress(sheet, new GridStretch(number(first), number(last)), EVERY_COLUMN);
    }

    private static int number(String digits) {
        return new BigInteger(digits).min(LARGEST).intValueExact();
    }
}
