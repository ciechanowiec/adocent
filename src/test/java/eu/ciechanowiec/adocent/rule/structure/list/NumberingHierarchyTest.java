package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureListMessage;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The seven-level ordered hierarchy counted within each actual list context.
 */
@ParameterizedClass
@EnumSource(Language.class)
class NumberingHierarchyTest {

    private final Language language;

    NumberingHierarchyTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"..", "...", "....", ".....", "......", "......."})
    void rejectsSkippedOpeningLevels(String marker, @TempDir Path root) {
        assertEquals(
            2, new StructureWorkspace(root, this.language).raised(
                "= Title\n\n" + marker + " first\n" + marker + " second\n", new NumberingDepth()
            ).size()
        );
    }

    @Test
    void acceptsTheFullHierarchy(@TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . One.
                    .. Two.
                    ... Three.
                    .... Four.
                    ..... Five.
                    ...... Six.
                    ....... Seven.
                    ....... Another seven.
                    ...... Another six.
                    ..... Another five.
                    .... Another four.
                    ... Another three.
                    .. Another two.
                    . Another one.
                    """, new NumberingDepth()
            )
        );
    }

    @Test
    void restartsWithinAnExample(@TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . A paragraph with an example.
                    +
                    ====
                    . First example paragraph.
                    . Second example paragraph.
                    ====
                    . Another paragraph.
                    """, new NumberingDepth()
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "**", "***", "-", "* [ ]", "- [x]"})
    void rejectsUnorderedItemsAtEveryPosition(String marker, @TempDir Path root) {
        assertEquals(
            List.of(
                WordingCatalog.carried().text(StructureListMessage.UNORDERED, this.language),
                WordingCatalog.carried().text(StructureListMessage.UNORDERED, this.language)
            ),
            new StructureWorkspace(root, this.language).raised(
                "= Title\n\n. Parent.\n" + marker + " first\n" + marker + " second\n. Sibling.\n",
                new NumberingDepth()
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.", "a.", "A.", "i)", "I)"})
    void rejectsExplicitOrderedMarkers(String marker, @TempDir Path root) {
        assertEquals(
            List.of(WordingCatalog.carried().text(StructureListMessage.EXPLICIT_NUMBER, this.language)),
            new StructureWorkspace(root, this.language).raised(
                "= Title\n\n" + marker + " Item.\n", new NumberingDepth()
            )
        );
    }

    @Test
    void reportsAnEighthLevelOnlyOnce(@TempDir Path root) {
        assertEquals(
            List.of(WordingCatalog.carried().formatted(StructureListMessage.MARKER_DOTS, this.language, 8)),
            new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    . One.
                    .. Two.
                    ... Three.
                    .... Four.
                    ..... Five.
                    ...... Six.
                    ....... Seven.
                    ........ Eight.
                    """,
                new NumberingDepth()
            )
        );
    }

    @Test
    void rejectsADotMarkerThatSkipsAnIntermediateLevel(@TempDir Path root) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(StructureListMessage.LEVEL_MARKER, this.language, 2, "..", "....")
            ),
            new StructureWorkspace(root, this.language).raised("= Title\n\n. One.\n.... Four.\n", new NumberingDepth())
        );
    }

    @Test
    void recognizesIndentedOrderedMarkers(@TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(
                "= Title\n\n. Parent.\n  .. Child.\n  .. Other child.\n. Sibling.\n", new NumberingDepth()
            )
        );
    }

    @Test
    void leavesLiteralMarkersAndDescriptionFieldsAlone(@TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(
                """
                    = Title

                    .Code sample
                    ----
                    * literal
                    - literal
                    1. literal
                    ........ literal
                    ----

                    Name:: Value.
                    Other name:: Another value.
                    """, new NumberingDepth()
            )
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 6, 7})
    void retainsContinuationChecksAtDeepOrderedLevels(int depth, @TempDir Path root) {
        assertEquals(
            List.of(
                WordingCatalog.carried().text(StructureListMessage.CONTINUATION_CONTENT, this.language)
            ),
            new StructureWorkspace(root, this.language).raised(
                "= Title\n\n" + ".".repeat(depth - 1) + " Parent.\n+\nAn attached explanation.\n"
                    + ".".repeat(depth) + " Child.\n", new ContinuationContent()
            )
        );
    }

    @Test
    @SneakyThrows
    void reportsUnorderedItemsAtTheirIncludedSourceLines(@TempDir Path root) {
        Files.writeString(root.resolve("nested.adoc"), "* First item.\n* Second item.\n");
        assertEquals(
            List.of("nested.adoc:1", "nested.adoc:2"),
            new NumberingDepth().findings(
                new StructureWorkspace(root, this.language).parsed("= Title\n\ninclude::nested.adoc[]\n")
            ).stream().map(finding -> finding.span().path() + ":" + finding.span().startLine()).toList()
        );
    }
}
