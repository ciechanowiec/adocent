package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the walk for a list item open above one line answers where the fixtures never take it.
 *
 * <p>The fixtures of the group all open with a document title, so the walk always meets a heading
 * before it runs out of lines, and none of them writes a paragraph directly under a list item. Those
 * two readings are checked here, through the rule that asks for them.
 */
class MarkerAboveTest {

    private static final String GLUED
        = "List item is glued to the paragraph above it with no blank line between them, so the list "
            + "opens no continuations and any `+` under it renders as literal text";

    @Test
    void findsNoItemOpenAboveAParagraphTheDocumentOpensWith(@TempDir Path root) {
        assertEquals(
            List.of(GLUED),
            new StructureWorkspace(root).raised(
                """
                    The steps are glued:
                    . The first step
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void findsNoItemOpenAboveAParagraphWrittenStraightUnderAHeading(@TempDir Path root) {
        assertEquals(
            List.of(GLUED),
            new StructureWorkspace(root).raised(
                """
                    = Title

                    == Alpha
                    The prose sits directly under the heading.
                    . A glued item
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void findsTheItemOpenAboveAParagraphWrittenUnderOne(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root).raised(
                """
                    = Title

                    == Alpha

                    * The first item
                    The prose is written under the item.
                    . A marker under the prose
                    """,
                new GluedListItem()
            )
        );
    }
}
