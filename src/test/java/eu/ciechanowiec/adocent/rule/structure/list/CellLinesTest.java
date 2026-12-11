package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureListMessage;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * What a table cell is read as, where the fixtures never take one.
 *
 * <p>The fixtures of the group write one table and one list in it, which is enough to prove that a
 * cell is read at all. What a cell can hold besides is read here: the cell beside it, whose items
 * are none of its own, the continuation attached under an item, which is no second item, the prose
 * of its own that ends a list, and a level nested inside another.
 *
 * <p>Which cells are read at all is read here too. A cell carries markup of its own only when its
 * lines are its own, so a cell sharing a line with the cell beside it and a cell opening its content
 * on the line of its own specifier are left to the reading that skips a table row, while a comment
 * written between a specifier and the content below it changes nothing.
 */
@ParameterizedClass
@EnumSource(Language.class)
class CellLinesTest {

    private final Language language;

    private final String ordered;

    private final String deep;

    private final String nested;

    CellLinesTest(Language language) {
        this.language = language;
        this.ordered = WordingCatalog.carried().formatted(StructureListMessage.LONE_ITEM, language, ".");
        this.deep = WordingCatalog.carried().formatted(StructureListMessage.MARKER_DOTS, language, 8);
        this.nested = WordingCatalog.carried().formatted(StructureListMessage.LONE_ITEM, language, "..");
    }

    @Test
    void countsTheItemsOfOneCellApartFromThoseOfTheCellBesideIt(@TempDir Path root) {
        assertEquals(
            List.of(this.ordered, this.ordered),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    a|
                    . the only item here
                    a|
                    . the only item there
                    |===
                    """,
                new LoneListItem()
            )
        );
    }

    @Test
    void countsAContinuationAttachedUnderAnItemAsNoItemOfItsOwn(@TempDir Path root) {
        assertEquals(
            List.of(this.ordered),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    a|
                    . the only item of the cell
                    +
                    the paragraph attached under it.
                    |===
                    """,
                new LoneListItem()
            )
        );
    }

    @Test
    void endsAListOfACellAtTheProseWrittenOfItsOwnBelowIt(@TempDir Path root) {
        assertEquals(
            List.of(this.ordered, this.ordered),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    a|
                    . the only item above the prose

                    the prose of its own.

                    . the only item below the prose
                    |===
                    """,
                new LoneListItem()
            )
        );
    }

    @Test
    void countsALevelNestedInsideACellApartFromTheLevelAroundIt(@TempDir Path root) {
        assertEquals(
            List.of(this.nested),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    a|
                    . the first item,
                    .. the only item nested under it,
                    . the second item.
                    |===
                    """,
                new LoneListItem()
            )
        );
    }

    @Test
    void countsNoListInACellThatWritesPlainTextAlone(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    |the text of one cell
                    |the text of the cell beside it
                    |===
                    """,
                new LoneListItem()
            )
        );
    }

    @Test
    void readsMarkupOfACellThatOpensItsContentOnTheLineOfItsOwnSpecifier(@TempDir Path root) {
        assertEquals(
            List.of(this.deep, this.deep),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    a|........ the eighth level on the line of the specifier
                    ........ the eighth level below it
                    |===
                    """,
                new NumberingDepth()
            )
        );
    }

    @Test
    void readsNoMarkupOfACellTheDocumentWritesAsPlainText(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    |........ the eighth level of a cell that parses no markup
                    |===
                    """,
                new NumberingDepth()
            )
        );
    }

    @Test
    void readsTheMarkupOfACellWrittenUnderACommentOfItsOwn(@TempDir Path root) {
        assertEquals(
            List.of(this.deep),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    a|
                    // The comment the parse drops before it places the cell
                    ........ the eighth level below the comment
                    |===
                    """,
                new NumberingDepth()
            )
        );
    }

    @Test
    void readsABlockNestedInsideACellAsABlockOfItsOwn(@TempDir Path root) {
        assertEquals(
            List.of(this.ordered),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    |===
                    a|
                    . the first item of the cell,
                    . the second item of the cell.
                    +
                    ====
                    . the only item of the block attached to it
                    ====
                    |===
                    """,
                new LoneListItem()
            )
        );
    }
}
