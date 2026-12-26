package eu.ciechanowiec.adocent.document.engine;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The rows of one table, each as tall as its tallest cell.
 *
 * <p>A column takes the share of the text width its cols attribute weighs it at, all columns alike
 * where the attribute states no weights, and a cell wraps at the width of its column less its padding.
 * A row is never split across pages, so each moves whole to the next page when it does not fit.
 *
 * @param cells   the text of every cell, row after row
 * @param weights the weight of every column
 */
record TableRows(List<String> cells, List<Double> weights) {

    private static final double LINE = 17.55;

    private static final double ROW_PADDING = 6;

    private static final double CELL_PADDING = 6;

    private static final double LIGHTEST = 1.0e-3;

    private static final Pattern COLUMNS = Pattern.compile("cols=\"?([^\",\\]]*(?:,[^\",\\]]*)*)\"?");

    private static final Pattern CELL_SEPARATOR = Pattern.compile("(?:^|\\s)[a-z0-9.+*^<>]*\\|");

    private static final Pattern REPEATED = Pattern.compile("^\\s*(\\d+)\\*(.*)$");

    private static final Pattern WEIGHT = Pattern.compile("^[^0-9]*?(\\d+(?:\\.\\d+)?)");

    TableRows {
        cells = List.copyOf(cells);
        weights = List.copyOf(weights);
    }

    /*
     * Reads a table from the lines written just above its opening delimiter, the nearest of which
     * states its cols attribute if any does, and the lines between its delimiters. Where no cols
     * attribute is written, the cells of the first row tell the columns.
     */
    static TableRows read(List<String> above, List<String> rows) {
        List<String> cells = CELL_SEPARATOR.splitAsStream(String.join("\n", rows))
            .map(String::strip)
            .filter(cell -> !cell.isEmpty())
            .toList();
        List<Double> weights = IntStream.range(0, above.size())
            .mapToObj(index -> COLUMNS.matcher(above.get(above.size() - 1 - index)))
            .filter(Matcher::find)
            .map(found -> weighed(found.group(1)))
            .findFirst()
            .orElseGet(() -> even(declaredInline(rows)));
        return new TableRows(cells, weights);
    }

    /*
     * The weights a cols attribute states, such as 1,3 or 3* or 20%,80%.
     */
    static List<Double> weighed(String declared) {
        Matcher repeated = REPEATED.matcher(declared);
        if (repeated.find()) {
            int columns = Math.max(1, Integer.parseInt(repeated.group(1)));
            return IntStream.range(0, columns).mapToObj(_ -> weight(repeated.group(2))).toList();
        }
        List<Double> weights = Arrays.stream(declared.split("[,;]")).filter(spec -> !spec.isBlank())
            .map(TableRows::weight).toList();
        return weights.isEmpty() ? List.of(1.0) : weights;
    }

    /**
     * Sets the rows on the pages, each with the footnotes its cells mark.
     *
     * @param flow      the pages to set the rows on
     * @param footnotes what the footnotes of the document print
     */
    void flowed(PageFlow flow, FootnoteTexts footnotes) {
        int columns = this.weights().size();
        int rows = (this.cells().size() + columns - 1) / columns;
        List<NotedText> read = this.cells().stream().map(cell -> NotedText.read(cell, footnotes)).toList();
        TableRows printed = new TableRows(read.stream().map(NotedText::text).toList(), this.weights());
        IntStream.range(0, rows).forEach(
            row -> {
                double notes = read.stream().skip((long) row * columns).limit(columns)
                    .mapToDouble(NotedText::height).sum();
                if (notes > 0) {
                    flow.noted(printed.height(row), notes);
                } else {
                    flow.kept(printed.height(row));
                }
            }
        );
    }

    private static List<Double> even(int columns) {
        return IntStream.range(0, columns).mapToObj(_ -> 1.0).toList();
    }

    private static int declaredInline(List<String> rows) {
        return rows.stream()
            .filter(row -> !row.isBlank())
            .findFirst()
            .map(row -> Math.toIntExact(row.chars().filter(character -> character == '|').count()))
            .map(count -> Math.max(1, count))
            .orElse(1);
    }

    private static double weight(String spec) {
        Matcher weight = WEIGHT.matcher(spec);
        return weight.find() ? Math.max(Double.parseDouble(weight.group(1)), LIGHTEST) : 1;
    }

    private double height(int row) {
        double whole = this.weights().stream().mapToDouble(Double::doubleValue).sum();
        int columns = this.weights().size();
        double tallest = IntStream.range(0, columns)
            .filter(column -> row * columns + column < this.cells().size())
            .mapToDouble(column -> this.lines(this.cells().get(row * columns + column), column, whole))
            .max()
            .orElse(1);
        return tallest * LINE + ROW_PADDING;
    }

    private double lines(String cell, int column, double whole) {
        double width = PrintedPictures.WIDTH * this.weights().get(column) / whole - CELL_PADDING;
        return PrintedText.lines(PrintedText.length(cell), PrintedText.perLine(width));
    }
}
