package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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
 * Only a section supplies default cross-reference wording. Bibliography citations keep their labels.
 */
@ParameterizedClass
@EnumSource(Language.class)
class AnchorReferenceTextTest {

    private static final String TARGETS = """

        [[term]]A defined term.

        [[topic]]
        == Topic

        [[sources]]
        == Sources

        . [[report,Annual Report]]_Annual Report_
        [horizontal.source-fields]
        Type:: Report
        """;

    private final Language language;

    AnchorReferenceTextTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "See xref:#term[the term].",
            "See xref:term[the term].",
            "See xref:#term[`the term`].",
            "See xref:#term[`value[]`].",
            "See xref:#topic[].",
            "See xref:topic[].",
            "See xref:#topic[the topic].",
            "See xref:#report[the report].",
            "See xref:report[the report].",
            "See <<report>>.",
            "See xref:other.adoc#term[].",
            "See xref:other.adoc[].",
            "See xref:#missing[].",
            "See `xref:#term[]`.",
            "See +xref:#term[]+.",
            "See +++xref:#term[]+++.",
            "See \\xref:#term[].",
            "// See xref:#term[].",
            "----\nSee xref:#term[].\n----"
        }
    )
    void acceptsExplicitTextAndSectionDefaults(String prose, @TempDir Path root) {
        assertEquals(List.of(), findings(root, prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "See xref:#term[].",
            "See xref:term[].",
            "See xref:#term[ ].",
            "See xref:term[\t].",
            "See xref:#topic[ ].",
            "See xref:topic[\t].",
            "See xref:#report[].",
            "See xref:report[]."
        }
    )
    void rejectsMissingNonSectionTextAndWhitespaceOnlyLinks(String prose, @TempDir Path root) {
        List<Finding> findings = findings(root, prose);
        assertEquals(1, findings.size(), prose);
        assertEquals(5, findings.getFirst().span().startColumn());
    }

    @Test
    @SneakyThrows
    void reportsTheOriginalLocationOfAnIncludedReference(@TempDir Path root) {
        Files.writeString(root.resolve("reference.adoc"), "See xref:term[].\n");
        List<Finding> findings = findings(root, "include::reference.adoc[]");
        assertEquals(1, findings.size());
        assertEquals(Path.of("reference.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(5, findings.getFirst().span().startColumn());
    }

    @Test
    void preservesSectionReferenceDefaultsForAStandaloneBlockIdentifier(@TempDir Path root) {
        String prose = "See xref:#native-section[].\n\n[#native-section]\n== Native Section\n\nA paragraph.";
        assertEquals(List.of(), findings(root, prose));
        List<Finding> blank = findings(root, prose.replace("native-section[]", "native-section[ ]"));
        assertEquals(1, blank.size());
        assertEquals(Path.of("document.adoc"), blank.getFirst().span().path());
        assertEquals(3, blank.getFirst().span().startLine());
        assertEquals(5, blank.getFirst().span().startColumn());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupMessage.BLANK_LINK_TEXT, this.language, "native-section"),
            blank.getFirst().message()
        );
        assertEquals(List.of(), findings(root, prose));
    }

    @Test
    void requiresExplicitTextWhenProseAfterAnAnchorSeparatesItFromTheHeading(@TempDir Path root) {
        String section = "See xref:#inline-term[].\n\n[[inline-term]]\n== Next Topic\n\nA paragraph.";
        assertEquals(List.of(), findings(root, section));
        String paragraph = section.replace("[[inline-term]]\n", "[[inline-term]]A defined term.\n\n");
        List<Finding> missing = findings(root, paragraph);
        assertEquals(1, missing.size());
        assertEquals(Path.of("document.adoc"), missing.getFirst().span().path());
        assertEquals(3, missing.getFirst().span().startLine());
        assertEquals(5, missing.getFirst().span().startColumn());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupMessage.MISSING_LINK_TEXT, this.language, "inline-term"),
            missing.getFirst().message()
        );
        assertEquals(List.of(), findings(root, paragraph.replace("inline-term[]", "inline-term[the term]")));
        assertEquals(List.of(), findings(root, section));
    }

    @SneakyThrows
    private List<Finding> findings(Path root, String prose) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Reference Example\n\n" + prose + "\n" + TARGETS);
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), this.language).parsed();
        return new AnchorReferenceText().findings(document);
    }
}
