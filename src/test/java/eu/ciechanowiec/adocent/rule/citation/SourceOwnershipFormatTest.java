package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationBibliographyMessage;
import eu.ciechanowiec.adocent.facts.message.CitationEntryMessage;
import eu.ciechanowiec.adocent.facts.message.FindingWording;
import eu.ciechanowiec.adocent.rule.NativeRecords;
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
 * Native ownership and physical field layouts affect the actual bibliography rule verdict.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SourceOwnershipFormatTest {

    private static final String CONTROL = """
        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Title:: Record
        Request of:: 21 September 2026
        By:: email
        """;

    private final Language language;

    SourceOwnershipFormatTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"backend-html5", "unavailable"})
    void acceptsCompleteFieldsAroundActiveAndInactiveDirectives(String attribute, @TempDir Path root) {
        assertEquals(List.of(), findings(root, CONTROL));
        assertEquals(
            List.of(), findings(
                root, CONTROL.replace(
                    "Request of::",
                    "ifdef::" + attribute + "[]\nStatus:: unknown\nendif::[]\nRequest of::"
                )
            )
        );
        assertEquals(List.of(), findings(root, CONTROL));
    }

    @Test
    void rejectsADetachedRecordAtTheItemAndItsOwnFirstTerm(@TempDir Path root) {
        assertEquals(List.of(), findings(root, CONTROL));
        List<Finding> found = findings(
            root, CONTROL.replace("[horizontal.source-fields]", "\n//\n\n[horizontal.source-fields]")
        );
        assertEquals(
            List.of(4, 4, 9), found.stream().map(finding -> finding.span().startLine()).sorted()
                .toList()
        );
        assertEquals(
            1, found.stream().filter(
                finding -> this.said(CitationEntryMessage.FIELDS_LIST).equals(finding.message())
            ).count()
        );
        assertEquals(List.of(), findings(root, CONTROL));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Title::\n+\n----\nRecord\n----", "Title::\nType:: Report"})
    void rejectsAttachedBlocksAndSharedDescriptionsAtTheirOriginalTerms(String title, @TempDir Path root) {
        assertEquals(List.of(), findings(root, CONTROL));
        List<Finding> found = findings(root, CONTROL.replace("Title:: Record", title));
        assertEquals(List.of(6, 7), found.stream().map(finding -> finding.span().startLine()).sorted().toList());
        assertEquals(
            title.contains("----") ? 1 : 2, found.stream().filter(
                finding -> this.said(CitationEntryMessage.FIELD_LINE).equals(finding.message())
            ).count()
        );
        assertEquals(List.of(), findings(root, CONTROL));
    }

    @Test
    void rejectsACommentInterruptedWrappedValueWithoutAFalseForeignLine(@TempDir Path root) {
        assertEquals(List.of(), findings(root, CONTROL));
        List<Finding> found = findings(
            root, CONTROL.replace("Title:: Record", "Title:: A long\n// Comment\nrecord title")
        );
        assertEquals(1, found.size());
        assertEquals(this.said(CitationEntryMessage.FIELD_LINE), found.getFirst().message());
        assertEquals(6, found.getFirst().span().startLine());
        assertEquals(List.of(), findings(root, CONTROL));
    }

    @Test
    void rejectsAnUncitedOuterUnorderedRecordAndRetainsItsIndependentPlacementFinding(@TempDir Path root) {
        String section = "[[sources]]\n== Sources\n\n";
        String ordered = CONTROL.replace(section, "") + "\n" + section;
        String unordered = ordered.replace(". [[", "* [[");
        String placement = this.said(CitationBibliographyMessage.RECORD_OUTSIDE);
        List<Finding> found = findings(root, unordered);
        assertEquals(List.of(1, 1), found.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(
            List.of(
                this.said(CitationBibliographyMessage.RECORD_ITEM),
                placement
            ), found.stream().map(Finding::message).toList()
        );
        assertEquals(List.of(), findings(root, unordered.replace("[horizontal.source-fields]", "[horizontal]")));
        List<Finding> restored = findings(root, ordered);
        assertEquals(List.of(placement), restored.stream().map(Finding::message).toList());
        assertEquals(List.of(1), restored.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(List.of(), findings(root, CONTROL));
    }

    @SneakyThrows
    private List<Finding> findings(Path root, String text) {
        Files.writeString(root.resolve("records.adoc"), new NativeRecords(this.language).text(text));
        List<Finding> found = new BibliographyFormat().findings(
            new CitationWorkspace(root, this.language)
                .parsed(CitationWorkspace.around("include::records.adoc[]"))
        );
        assertEquals(
            List.of(), found.stream().filter(
                finding -> !Path.of("records.adoc").equals(finding.span().path())
                    || finding.span().startColumn() != 1
            ).toList()
        );
        return found;
    }

    private String said(FindingWording message, Object... arguments) {
        return WordingCatalog.carried().formatted(message, this.language, arguments);
    }
}
