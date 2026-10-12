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
 * What the rules about swallowed markup report once the parse rather than the walk decides.
 *
 * <p>The fixtures of the group write one document per rule, which shows the defect and the shape
 * that avoids it. What the parse settles beyond that is read here: the constructs a walk of the
 * lines reads as a defect while the renderer honours them, and the constructs it reads as sound
 * while the renderer swallows them.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SwallowedMarkupTest {

    private static final String GLUED_MARKER
        = "List item is glued to the paragraph above it with no blank line between them, so the "
            + "list opens no continuations and any `+` under it renders as literal text";

    private static final String DETACHED
        = "Deeper list follows a continuation paragraph without the required extra `+` line";

    private final Language language;

    SwallowedMarkupTest(Language language) {
        this.language = language;
    }

    @Test
    void readsADescriptionListOpenedUnderABlankLineAsTheListItIs(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    The terms are:

                    first:: the first entry
                    second:: the second entry
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void readsADescriptionListGluedToTheProseAboveItAsSwallowed(@TempDir Path root) {
        assertEquals(
            List.of(GLUED_MARKER),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    The terms are:
                    first:: the first entry
                    second:: the second entry
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void readsAMarkerWrittenInsideAVerseAsTheTextTheVerseShows(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    [verse]
                    ____
                    The steps are:
                    . one
                    . two
                    ____
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void readsAListInsideAQuoteAsTheListTheRendererOpens(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    ____
                    The wording of the quote.

                    . the first item
                    . the second item
                    ____
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void requiresExtraPlusEvenWhenTheRendererNestsAfterABlankLine(@TempDir Path root) {
        assertEquals(
            List.of("Deeper list follows a continuation paragraph without the required extra `+` line"),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . The parent item
                    +
                    The continuation paragraph.

                    .. The first nested item
                    .. The second nested item
                    """,
                new ContinuationContent()
            )
        );
    }

    @Test
    void readsADeeperListWrittenWithNoBlankLineAsSwallowed(@TempDir Path root) {
        assertEquals(
            List.of(DETACHED),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . The parent item
                    +
                    The continuation paragraph.
                    .. The nested item
                    """,
                new ContinuationContent()
            )
        );
    }

    @Test
    void readsASecondContinuationOfOneItemAsTheAttachmentItIs(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    * The item the two blocks are attached to
                    +
                    The first attached block of prose.
                    +
                    The second attached block of prose.

                    * The second item
                    """,
                new OrphanContinuation()
            )
        );
    }

    @Test
    void retainsANewSentenceWrappedInsideAnItem(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . The first step.
                    . The second step.
                    This prose is absorbed into the second step.
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void readsAnItemWrappedAcrossTwoLinesAsTheOneItemItIs(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . The first step.
                    . The second step runs on and is wrapped
                    across two source lines mid-sentence.
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void readsProseUnderAFragmentItemAsTheWordingOfThatItem(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    * the first step,
                    * the second step
                    the wording the item carries on with.
                    """,
                new GluedListItem()
            )
        );
    }

    @Test
    void readsASwallowedMarkerOfTheParentsOwnLevelAsNoDeeperList(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . The parent item
                    +
                    The continuation paragraph.
                    . A sibling item at the same level
                    """,
                new ContinuationContent()
            )
        );
    }

    @Test
    void readsAMarkerSwallowedByPlainProseAsNoDeeperList(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    The steps are:
                    .. The first step
                    .. The second step
                    """,
                new ContinuationContent()
            )
        );
    }

    @Test
    void readsAMarkerUnderAnUnattachedContinuationAsNoDeeperList(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    A paragraph of prose.
                    +
                    The continuation paragraph.
                    .. The nested item
                    """,
                new ContinuationContent()
            )
        );
    }

    @Test
    void readsASwallowedMarkerShallowerThanItsParentAsNoDeeperList(@TempDir Path root) {
        assertEquals(
            List.of(),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    .. The parent item written at the second level
                    +
                    The continuation paragraph.
                    . A marker of the first level
                    """,
                new ContinuationContent()
            )
        );
    }

    @Test
    void readsADeeperListUnderTheSecondBlockOfAnItemAsSwallowed(@TempDir Path root) {
        assertEquals(
            List.of(DETACHED),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . The parent item
                    +
                    The first attached block of prose.
                    +
                    The second attached block of prose.
                    .. The nested item
                    """,
                new ContinuationContent()
            )
        );
    }
}
