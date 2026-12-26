package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.ProcessingInstruction;

/**
 * The widths of the columns of a table, read off their specifications as shares of the width of the
 * text.
 *
 * <p>A width is read as the number its digits and points make, such as fifteen of fifteen stars or
 * one and a half of one and a half inches, whatever its unit. The widths are known only when every
 * column specifies a number above zero, and are then the shares each takes of all of them together.
 * A table that takes only part of the text says so in the first formatting instruction it holds, by
 * the percentage of the text it takes, and its columns share that part. An instruction that says
 * something else, or a percentage that is no number, leaves the table the whole of the text.
 */
@UtilityClass
public final class ColumnWidths {

    private static final Pattern NUMBER = Pattern.compile("\\d+(\\.\\d+)?");

    private static final Pattern OTHER = Pattern.compile("[^0-9.]");

    private static final Pattern TABLE_WIDTH = Pattern.compile("table-width=\"([^\"]*)\"");

    private static final String FORMATTING = "dbfo";

    private static final double PERCENT = 100;

    private static final double WHOLE = 1;

    /**
     * Reads the widths of the columns of a group.
     *
     * @param specifications the column specifications, none when the group specifies no column
     * @param share          the share of the width of the text the table takes, one for all of it
     * @param count          the number of columns
     * @return the share of the width of the text each column takes, all zero when they are not known
     */
    static List<Double> of(List<Element> specifications, double share, int count) {
        List<Optional<Double>> read = specifications.stream().map(ColumnWidths::width).toList();
        if (read.isEmpty() || read.stream().anyMatch(Optional::isEmpty)) {
            return Collections.nCopies(count, 0.0);
        }
        List<Double> widths = read.stream().map(Optional::orElseThrow).toList();
        double total = widths.stream().reduce(0.0, Double::sum);
        return widths.stream().map(width -> share == WHOLE ? width / total : width * (share / total)).toList();
    }

    /**
     * Reads the share of the width of the text a table takes.
     *
     * @param table the table
     * @return the share, one when the table takes the whole of the text
     */
    public static double share(Element table) {
        return Nodes.children(table).stream().filter(ProcessingInstruction.class::isInstance)
            .map(ProcessingInstruction.class::cast)
            .filter(instruction -> FORMATTING.equals(instruction.getTarget())).findFirst()
            .map(instruction -> TABLE_WIDTH.matcher(instruction.getData())).filter(Matcher::find)
            .flatMap(matched -> number(matched.group(1))).map(percentage -> percentage / PERCENT).orElse(WHOLE);
    }

    private static Optional<Double> width(Element specification) {
        return Nodes.attribute(specification, "colwidth").flatMap(width -> number("0" + width))
            .filter(width -> width > 0);
    }

    private static Optional<Double> number(String text) {
        String numerals = OTHER.matcher(text).replaceAll("");
        return NUMBER.matcher(numerals).matches() ? Optional.of(Double.parseDouble(numerals)) : Optional.empty();
    }
}
