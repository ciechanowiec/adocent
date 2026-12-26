package eu.ciechanowiec.adocent.rule.source.extraction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import eu.ciechanowiec.adocent.rule.source.workbook.CellLayout;
import eu.ciechanowiec.adocent.rule.source.workbook.GridStretch;
import eu.ciechanowiec.adocent.rule.source.workbook.PricedWorkbooks;
import eu.ciechanowiec.adocent.rule.source.workbook.SheetCell;
import eu.ciechanowiec.adocent.rule.source.workbook.WorkbookCells;
import eu.ciechanowiec.adocent.rule.source.workbook.WorkbookFiles;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The readings a run remembers hold at most a fixed number of workbook cells together, forgetting the
 * reading asked for least recently, and a reading made again is the same reading.
 */
class ReadingMemoTest {

    private static final long CAPACITY = 3;

    @Test
    void forgetsTheWorkbookAskedForLeastRecentlyOnceTheCellsWouldNotFit(@TempDir Path root) {
        ReadingMemo memo = new ReadingMemo(CAPACITY);
        ArchiveState first = state(root, ".xlsx", PricedWorkbooks.office());
        ArchiveState plain = state(root, ".txt", "plain".getBytes(StandardCharsets.UTF_8));
        ReadText text = ReadText.read(Optional.of("plain"));
        ReadText small = ReadText.gridded(cells("Oak chair", "Pine table"));
        assertSame(text, memo.kept(plain, text));
        assertSame(small, memo.kept(first, small));
        memo.recalled(plain);
        ArchiveState second = state(root, ".ods", PricedWorkbooks.open());
        ReadText other = ReadText.gridded(cells("Delivery", "Returns"));
        assertSame(other, memo.kept(second, other));
        assertEquals(Optional.empty(), memo.recalled(first));
        assertEquals(Optional.of(text), memo.recalled(plain));
        assertSame(other, memo.kept(second, ReadText.gridded(cells("Again"))));
        ReadText large = ReadText.gridded(cells("One", "Two", "Three", "Four"));
        assertSame(large, memo.kept(first, large));
        assertEquals(Optional.of(large), memo.recalled(first));
        assertEquals(Optional.empty(), memo.recalled(second));
    }

    private static WorkbookCells cells(String... texts) {
        CellLayout layout = new CellLayout();
        IntStream.range(0, texts.length).forEach(
            column -> add(layout, new SheetCell(0, GridStretch.of(1), GridStretch.of(column + 1), texts[column], false))
        );
        return layout.laid(List.of("S"));
    }

    @SneakyThrows
    private static void add(CellLayout layout, SheetCell cell) {
        layout.add(cell);
    }

    private static ArchiveState state(Path root, String suffix, byte[] bytes) {
        return ArchiveState.of(root.resolve(WorkbookFiles.written(root, suffix, bytes)));
    }
}
