package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationEntryMessage;
import eu.ciechanowiec.adocent.facts.message.FindingWording;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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
 * Every way one bibliography entry can depart from the written form of an entry.
 *
 * <p>The four fixtures of the rule show a bibliography that is not written as one, which is what an
 * author most often writes, and leave no room for the entry-level departures. Each of those is
 * written here in a bibliography of its own, so that the entry departs in one way and the finding
 * raised over it is the finding about that way.
 */
@ParameterizedClass
@EnumSource(Language.class)
class EntryFormTest {

    private static final char NARROW_NO_BREAK = 0x202F;
    private static final char NO_BREAK = 0xA0;

    private static final String OPENED = """
        [[sources]]
        == Sources

        """;

    private static final String FIELDS = """
        [horizontal.source-fields]
        Title:: Storage of customer records
        """;

    private final Language language;

    EntryFormTest(Language language) {
        this.language = language;
    }

    @Test
    void objectsToAnAnchorThatIsNotWrittenInKebabCase(@TempDir Path root) {
        assertEquals(
            List.of(this.said(CitationEntryMessage.ANCHOR_CASE, "Storage_Spec")),
            raised(root, ". [[Storage_Spec,Storage Specification]]_Storage Specification_\n" + FIELDS)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[[storage-spec]]", "[[storage-spec,]]", "[[storage-spec, ]]", "[[storage-spec," + NO_BREAK + "]]",
            "[[storage-spec," + NARROW_NO_BREAK + "]]"}
    )
    void objectsToAnEntryThatDeclaresNoReferenceLabel(String anchor, @TempDir Path root) {
        assertEquals(
            List.of(this.said(CitationEntryMessage.NO_LABEL)),
            raised(root, ". " + anchor + "_Storage Specification_\n" + FIELDS)
        );
    }

    @Test
    void objectsToAReferenceLabelThatRepeatsTheAnchor(@TempDir Path root) {
        assertEquals(
            List.of(this.said(CitationEntryMessage.LABEL_REPEATS_ANCHOR)),
            raised(root, ". [[storage-spec,storage-spec]]_storage-spec_\n" + FIELDS)
        );
    }

    @Test
    void objectsToAnItemThatDoesNotRepeatTheLabelInItalics(@TempDir Path root) {
        assertEquals(
            List.of(
                this.said(CitationEntryMessage.ITEM_LABEL, "Storage Specification", "_Storage Specification_")
            ),
            raised(root, ". [[storage-spec,Storage Specification]]Storage Specification\n" + FIELDS)
        );
    }

    @Test
    void objectsToFieldsThatDoNotOpenWithTheHorizontalAttribute(@TempDir Path root) {
        assertEquals(
            List.of(
                this.said(CitationEntryMessage.FIELDS_OPENING, "[horizontal.source-fields]")
            ),
            raised(
                root,
                """
                    . [[storage-spec,Storage Specification]]_Storage Specification_
                    Title:: Storage of customer records
                    """
            )
        );
    }

    @Test
    void objectsOnlyToTheRepeatedFieldWhenTheTitleMatchesTheLabel(@TempDir Path root) {
        assertEquals(
            List.of(
                this.said(CitationEntryMessage.FIELD_TWICE, "Type")
            ),
            raised(
                root,
                """
                    . [[storage-spec,Storage Specification]]_Storage Specification_
                    [horizontal.source-fields]
                    Title:: Storage Specification
                    Type:: Specification
                    Type:: Specification
                    """
            )
        );
    }

    @Test
    @SneakyThrows
    void acceptsAnEntryWhoseFieldsAreInAnIncludedFile(@TempDir Path root) {
        Files.writeString(
            root.resolve("entry.adoc"), ". [[storage-spec,Storage Specification]]_Storage Specification_\n" + FIELDS
        );
        assertEquals(List.of(), raised(root, "include::entry.adoc[]"));
    }

    @Test
    @SneakyThrows
    void reportsAMissingIncludedLabelAtItsOriginalLine(@TempDir Path root) {
        Files.writeString(root.resolve("entry.adoc"), ". [[storage-spec]]_Storage Specification_\n" + FIELDS);
        List<Finding> findings = new BibliographyFormat().findings(
            new CitationWorkspace(root, this.language).parsed(
                CitationWorkspace.around(OPENED + "include::entry.adoc[]")
            )
        );
        assertEquals(
            List.of(this.said(CitationEntryMessage.NO_LABEL)),
            findings.stream().map(Finding::message).toList()
        );
        assertEquals(Path.of("entry.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
    }

    @Test
    @SneakyThrows
    void reportsADuplicateFieldAtTheFieldIncludesOriginalLocation(@TempDir Path root) {
        Files.writeString(root.resolve("entry.adoc"), ". [[record,Record]]_Record_\ninclude::fields.adoc[]\n");
        Path fields = root.resolve("fields.adoc");
        String valid = "[horizontal.source-fields]\nTitle:: Record\nType:: Report\n";
        Files.writeString(fields, valid);
        assertEquals(List.of(), raised(root, "include::entry.adoc[]"));
        Files.writeString(fields, valid + "Type:: Report\n");
        List<Finding> findings = new BibliographyFormat().findings(
            new CitationWorkspace(root, this.language).parsed(
                CitationWorkspace.around(OPENED + "include::entry.adoc[]")
            )
        );
        assertEquals(
            List.of(this.said(CitationEntryMessage.FIELD_TWICE, "Type")),
            findings.stream().map(Finding::message).toList()
        );
        assertEquals(Path.of("fields.adoc"), findings.getFirst().span().path());
        assertEquals(4, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
        Files.writeString(fields, valid);
        assertEquals(List.of(), raised(root, "include::entry.adoc[]"));
    }

    @Test
    @SneakyThrows
    void checksTheAttributeFollowingEachRepeatedHeaderEncounter(@TempDir Path root) {
        Files.writeString(root.resolve("header.adoc"), ". [[record,Record]]_Record_\n");
        String item = "include::header.adoc[]\n[horizontal.source-fields]\nTitle:: Record\n";
        assertEquals(List.of(), lastForm(root, item + "\n" + item));
        List<Finding> findings = lastForm(root, item + "\n" + item.replace("horizontal", "vertical"));
        assertEquals(1, findings.size());
        assertEquals(
            this.said(CitationEntryMessage.FIELDS_OPENING, "[horizontal.source-fields]"),
            findings.getFirst().message()
        );
        assertEquals(Path.of("header.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
        assertEquals(List.of(), lastForm(root, item + "\n" + item));
    }

    private List<Finding> lastForm(Path root, String items) {
        ParsedDocument document = new CitationWorkspace(root, this.language).parsed(
            CitationWorkspace.around(OPENED + items)
        );
        return new EntryForm(new BibliographyItems(document.document().source()).all().getLast(), this.language)
            .findings();
    }

    private List<String> raised(Path root, String entry) {
        return new CitationWorkspace(root, this.language)
            .raised(CitationWorkspace.around(OPENED + entry), new BibliographyFormat());
    }

    private String said(FindingWording message, Object... arguments) {
        return WordingCatalog.carried().formatted(message, this.language, arguments);
    }
}
