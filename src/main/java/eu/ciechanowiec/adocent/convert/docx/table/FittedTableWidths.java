package eu.ciechanowiec.adocent.convert.docx.table;

import eu.ciechanowiec.adocent.convert.docx.wordml.PageArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Every table of a converted DOCX, fitted to the room a line of body text has.
 *
 * <p>The converter asks for a table the full width of whatever holds it and, for a table inside a
 * list, offsets it as well, so a word processor lays out the full width and then pushes it right and
 * the far edge falls off the page. Asking instead for the room that is left after the offset lines
 * both edges of a table up with the prose around it, and scaling the columns to that keeps their
 * proportions.
 *
 * <p>A word processor also starts the grid of a table one cell margin left of where it is offset to,
 * so a table offset by nothing juts a margin past the prose on one side and stops a margin short on
 * the other. Offsetting by one cell margin more puts both edges where they belong. The record of a
 * source has no edges to line up and is left where it is.
 */
public record FittedTableWidths() implements PartTransform {

    private static final XmlRewrite TABLES = new XmlRewrite(WordTable.tables().pattern());

    private static final XmlRewrite CELL_WIDTHS = new XmlRewrite(
        "<w:tcW w:w=\"(\\d+)\" w:type=\"dxa\"\\s*/>"
    );

    private static final Pattern INDENT = Pattern.compile("<w:tblInd w:w=\"(\\d+)\" w:type=\"dxa\"\\s*/>");

    private static final Pattern WIDTH = Pattern.compile("<w:tblW [^/]*/>");

    private static final Pattern GRID = Pattern.compile("<w:tblGrid>(.*?)</w:tblGrid>", Pattern.DOTALL);

    private static final Pattern COLUMN = Pattern.compile("<w:gridCol w:w=\"(\\d+)\"\\s*/>");

    private static final int CELL_MARGIN = 108;

    @Override
    public String applied(String xml) {
        return TABLES.in(xml, table -> fitted(table.group()));
    }

    private static String fitted(String table) {
        Matcher grid = GRID.matcher(table);
        return grid.find() ? fitted(table, grid) : table;
    }

    /*
     * A table whose columns are known, fitted to the room a line of body text has. A table declaring
     * no width at all, or one standing so far right that no room is left, is left exactly as it is.
     */
    private static String fitted(String table, MatchResult grid) {
        List<Integer> columns = COLUMN.matcher(grid.group(1)).results()
            .map(column -> Integer.valueOf(column.group(1)))
            .toList();
        int total = columns.stream().mapToInt(Integer::intValue).sum();
        int indent = offset(table);
        int budget = PageArea.usable() - indent;
        if (total <= 0 || budget <= 0) {
            return table;
        }
        String written = table.substring(0, grid.start()) + drawn(shares(columns, total, budget))
            + table.substring(grid.end());
        return CELL_WIDTHS.in(
            nudged(sized(written, budget), indent, budget),
            cell -> "<w:tcW w:w=\"" + Integer.parseInt(cell.group(1)) * budget / total
                + "\" w:type=\"dxa\" />"
        );
    }

    /*
     * The columns, each taking the share of the room it took of the old total, with whatever the
     * division rounded away given to the last of them so that the columns add up to the room exactly.
     */
    private static List<Integer> shares(List<Integer> columns, int total, int budget) {
        List<Integer> written = new ArrayList<>(columns.size());
        int taken = 0;
        for (int column : columns) {
            int share = Math.max(1, column * budget / total);
            written.add(share);
            taken += share;
        }
        int last = written.size() - 1;
        written.set(last, written.get(last) + budget - taken);
        return written;
    }

    private static String drawn(List<Integer> columns) {
        return columns.stream()
            .map(column -> "<w:gridCol w:w=\"" + column + "\" />")
            .collect(Collectors.joining("", "<w:tblGrid>", "</w:tblGrid>"));
    }

    private static String nudged(String table, int indent, int budget) {
        if (WordTable.records(table)) {
            return table;
        }
        String written = "<w:tblInd w:w=\"" + (indent + CELL_MARGIN) + "\" w:type=\"dxa\" />";
        Matcher offset = INDENT.matcher(table);
        return offset.find()
            ? XmlRewrite.once(table, offset.group(), written)
            : XmlRewrite.once(table, width(budget), width(budget) + written);
    }

    private static String width(int budget) {
        return "<w:tblW w:w=\"" + budget + "\" w:type=\"dxa\" />";
    }

    private static int offset(String table) {
        Matcher declared = INDENT.matcher(table);
        return declared.find() ? Integer.parseInt(declared.group(1)) : 0;
    }

    /*
     * The table asking for a plain width rather than the whole of whatever holds it. A table that
     * asks for no width at all is left asking for none.
     */
    private static String sized(String table, int budget) {
        Matcher declared = WIDTH.matcher(table);
        return declared.find() ? XmlRewrite.once(table, declared.group(), width(budget)) : table;
    }
}
