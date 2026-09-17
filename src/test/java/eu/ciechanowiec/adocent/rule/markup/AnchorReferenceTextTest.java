package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Only a section supplies default cross-reference wording. Bibliography citations keep their labels.
 */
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

    @SneakyThrows
    private static List<Finding> findings(Path root, String prose) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Reference Example\n\n" + prose + "\n" + TARGETS);
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
        return new AnchorReferenceText().findings(document);
    }
}
