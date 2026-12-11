package eu.ciechanowiec.adocent.rule.source.workbook;

import java.util.List;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * Where every cell with text of a workbook stands, read out of the reading for the tests to assert.
 *
 * <p>The reading keeps the places of its cells as numbers, and the tests turn them back into cells to
 * prove where each cell was laid out.
 */
@UtilityClass
final class CellSpans {

    /**
     * Gives where every cell that has text stands.
     *
     * @param cells the reading of a workbook
     * @return each cell, with its text, and where its text stands, in the order of the grid
     */
    static List<CellSpan> of(WorkbookCells cells) {
        CellTable table = cells.table();
        return IntStream.range(0, table.size())
            .mapToObj(
                index -> new CellSpan(
                    new SheetCell(
                        table.sheet(index), table.rows(index), table.columns(index),
                        cells.text().substring(table.start(index), table.end(index)), table.numeric(index)
                    ),
                    table.start(index),
                    table.end(index)
                )
            ).toList();
    }
}
