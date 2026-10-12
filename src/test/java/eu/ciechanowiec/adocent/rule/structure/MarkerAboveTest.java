package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * What the walk for a list item open above one line answers where the fixtures never take it.
 *
 * <p>The fixtures of the group all open with a document title, so the walk always meets a heading
 * before it runs out of lines, and none of them writes a paragraph directly under a list item. Those
 * two readings are checked here, through the rule that asks for them.
 */
@ParameterizedClass
@EnumSource(Language.class)
class MarkerAboveTest {

    private static final String GLUED
        = "List item is glued to the paragraph above it with no blank line between them, so the list "
            + "opens no continuations and any `+` under it renders as literal text";

    private final Language language;

    MarkerAboveTest(Language language) {
        this.language = language;
    }

    @Test
    void findsNoItemOpenAboveAParagraphTheDocumentOpensWith(@TempDir Path root) {
        assertEquals(
            List.of(GLUED),
            new StructureWorkspace(root, this.language).raised(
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
            new StructureWorkspace(root, this.language).raised(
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
            new StructureWorkspace(root, this.language).raised(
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
