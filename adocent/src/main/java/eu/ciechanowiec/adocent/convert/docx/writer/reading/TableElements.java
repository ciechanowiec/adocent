package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;

/**
 * The readings of the DocBook elements of tables: a table with a title, a table without one, and
 * the tables a horizontal description list and a source record are rendered as.
 *
 * <p>Each is read as one table, whatever it is called, and only a table with a title has a caption.
 */
@UtilityClass
final class TableElements {

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement table = (element, reading) -> List.of(new TableReading(reading).table(element));
        return Map.ofEntries(Map.entry("table", table), Map.entry("informaltable", table));
    }
}
