package eu.ciechanowiec.adocent.rule.source.recognition;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The text recognized in a picture or in the pages of a scanned document, in the orders it can be read in.
 *
 * <p>The rows of a table carry a quote that runs along them, and its columns one that runs down a cell. Each
 * reading holds the whole text, so a quote is looked for in one of them at a time and never pieced together
 * out of both.
 *
 * @param rows    the text read row by row
 * @param columns the text with each table read column by column, or nothing when no table was found
 */
public record RecognizedText(String rows, Optional<String> columns) {

    private static final String LINE_BREAK = "\n";

    private static final String BLANK = " ";

    /*
     * A control character that no recognized text holds.
     */
    private static final String BETWEEN = Character.toString(0x1D);

    static RecognizedText of(List<List<ReadLine>> rows) {
        String said = joined(rows);
        return new RecognizedText(
            said, Optional.of(joined(new ColumnOrder(rows).ordered())).filter(ordered -> !ordered.equals(said))
        );
    }

    /**
     * Joins the texts of the pages of one document.
     *
     * @param pages the texts, in the order of the pages
     * @return the text of the document, with columns when any page has them
     */
    static RecognizedText paged(List<RecognizedText> pages) {
        String rows = pages.stream().map(RecognizedText::rows).collect(Collectors.joining(LINE_BREAK));
        String columns = pages.stream().map(page -> page.columns().orElse(page.rows()))
            .collect(Collectors.joining(LINE_BREAK));
        return new RecognizedText(rows, Optional.of(columns).filter(text -> !text.equals(rows)));
    }

    /**
     * Gives both readings as one text, to be kept in a file.
     *
     * @return the readings, which {@link #kept(String)} tells apart again
     */
    public String written() {
        return this.columns().map(text -> this.rows() + BETWEEN + text).orElse(this.rows());
    }

    /**
     * Reads back a text that was kept in a file.
     *
     * @param written what {@link #written()} gave
     * @return the readings
     */
    public static RecognizedText kept(String written) {
        int between = written.indexOf(BETWEEN);
        return between < 0 ? new RecognizedText(written, Optional.empty())
            : new RecognizedText(written.substring(0, between), Optional.of(written.substring(between + 1)));
    }

    private static String joined(List<List<ReadLine>> rows) {
        return rows.stream()
            .map(row -> row.stream().map(ReadLine::text).collect(Collectors.joining(BLANK)))
            .collect(Collectors.joining(LINE_BREAK));
    }
}
