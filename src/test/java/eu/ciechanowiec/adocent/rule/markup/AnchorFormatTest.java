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
 * Labels belong to bibliography entries at their actual source locations.
 */
class AnchorFormatTest {

    private static final String SOURCES = """
        [[sources]]
        == Sources

        . [[report,Annual Report]]_Annual Report_
        [horizontal.source-fields]
        Type:: Report
        """;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[[term]]A defined term.",
            "[[section]]\n== Section",
            ". [[item]]An ordinary item.",
            "[[sources]]\n== Sources",
            SOURCES,
            "[[sources]]\n== Sources\n\n. [[report]]_Annual Report_",
            "`[[term,Term]]`",
            "+[[term,Term]]+",
            "+++[[term,Term]]+++",
            "\\[[term,Term]]",
            "\\anchor:term[Term]",
            "----\n[[term,Term]]\n----",
            "....\n[reftext=Term]\n....",
            "++++\nanchor:term[Term]\n++++",
            "// [[term,Term]]",
            "////\n[[term,Term]]\n////",
            "[role=reftext]\nBody.",
            "[role=\"example,reftext=unused\"]\nBody.",
            "[role='example,reftext=unused']\nBody.",
            "[notreftext=unused]\nBody."
        }
    )
    void acceptsCanonicalAnchorsAndLeavesLiteralMarkupAlone(String prose, @TempDir Path root) {
        assertEquals(List.of(), findings(root, prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[[term,Term]]A definition.",
            "[[term,]]A definition.",
            "[[term, ]]A definition.",
            "[[topic,Topic]]\n== Topic",
            "[[sources,Sources]]\n== Sources",
            ". [[item,Item]]An ordinary item.",
            "[[sources]]\n== Sources\n\n[[ordinary,Ordinary]]A paragraph.",
            "anchor:term[Term]A definition.",
            "anchor:term[]A definition.",
            "[#topic,reftext=Label]\n== Topic",
            "[[topic]]\n[reftext=Label]\n== Topic",
            "[[topic]]\n[reftext=]\n== Topic",
            "[[topic]]\n[reftext=\"\"]\n== Topic",
            "[id=topic,reftext=Label]\n== Topic",
            "[role=example, reftext='Label']\nParagraph.",
            "[reftext=Label]\n[[topic]]\n== Topic"
        }
    )
    void rejectsLabelsOutsideBibliographyEntries(String prose, @TempDir Path root) {
        assertEquals(1, findings(root, prose).size(), prose);
    }

    @Test
    void doesNotExemptABodyAnchorSharingABibliographyIdentifier(@TempDir Path root) {
        List<Finding> findings = findings(root, ". [[report,Body Definition]]A definition.\n\n" + SOURCES);
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().span().startLine());
        assertEquals(3, findings.getFirst().span().startColumn());
    }

    @Test
    void doesNotExemptAnotherAnchorOnTheBibliographyItemLine(@TempDir Path root) {
        String written = SOURCES.replace("_Annual Report_", "_Annual Report_ [[other,Other Label]]");
        assertEquals(1, findings(root, written).size());
    }

    @Test
    @SneakyThrows
    void distinguishesIncludedBodyAndBibliographyLocations(@TempDir Path root) {
        Files.writeString(root.resolve("definition.adoc"), ". [[report,Body Definition]]A definition.\n");
        Files.writeString(root.resolve("sources.adoc"), SOURCES);
        List<Finding> findings = findings(root, "include::definition.adoc[]\n\ninclude::sources.adoc[]");
        assertEquals(1, findings.size());
        assertEquals(Path.of("definition.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(3, findings.getFirst().span().startColumn());
    }

    @Test
    @SneakyThrows
    void reportsIncludedReferenceAttributesAtTheirOriginalLocation(@TempDir Path root) {
        Files.writeString(root.resolve("section.adoc"), "[[topic]]\n[reftext=Label]\n== Topic\n");
        List<Finding> findings = findings(root, "include::section.adoc[]");
        assertEquals(1, findings.size());
        assertEquals(Path.of("section.adoc"), findings.getFirst().span().path());
        assertEquals(2, findings.getFirst().span().startLine());
        assertEquals(2, findings.getFirst().span().startColumn());
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, String prose) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Anchor Example\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        Document document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
        return new AnchorFormat().findings(document);
    }
}
