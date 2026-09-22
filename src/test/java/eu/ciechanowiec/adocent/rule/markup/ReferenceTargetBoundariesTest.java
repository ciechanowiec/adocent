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

class ReferenceTargetBoundariesTest {

    @ParameterizedTest
    @ValueSource(strings = {"https://example.test/other.adoc#part", "other\n.adoc#part", "other.html#part"})
    void leavesUnsupportedAddressesUnassessed(String address, @TempDir Path root) {
        Document document = parsed(root, "See xref:" + address + "[the part].");
        assertEquals(List.of(), document.markup().structure().orElseThrow().references().documents());
        assertEquals(List.of(), new SectionReferenceQualifier().findings(document));
    }

    @Test
    @SneakyThrows
    void doesNotReadAReferencedSymbolicLink(@TempDir Path root) {
        Files.writeString(root.resolve("other.adoc"), "= Other\n\n[[part]]\n== Part\n");
        Files.createSymbolicLink(root.resolve("linked.adoc"), Path.of("other.adoc"));
        Document document = parsed(root, "See xref:linked.adoc#part[Part].");
        assertEquals(List.of(), document.markup().structure().orElseThrow().references().documents());
        assertEquals(List.of(), new SectionReferenceQualifier().findings(document));
    }

    @Test
    void resolvesAnExplicitAddressOfTheCurrentDocumentWithoutAnotherAssessment(@TempDir Path root) {
        Document document = parsed(root, "[[part]]\n== Part\n\nSee xref:document.adoc#part[the part].");
        assertEquals(List.of(), document.markup().structure().orElseThrow().references().documents());
        assertEquals(1, new SelfReference().findings(document).size());
    }

    @Test
    @SneakyThrows
    void distinguishesAWholeDocumentFromItsGeneratedSectionTarget(@TempDir Path root) {
        Files.writeString(root.resolve("other.adoc"), "= Other\n\n== Part\n");
        Document document = parsed(root, "See xref:other.adoc[Other] and the section xref:other.adoc#_part[].");
        assertEquals(1, document.markup().structure().orElseThrow().references().documents().size());
        assertEquals(List.of(), new ExplicitAnchors().findings(document));
        assertEquals(List.of(), new SectionReferenceQualifier().findings(document));
    }

    @Test
    void distinguishesAnUnheadedPreambleAndAReferenceInsideItsHeading(@TempDir Path root) {
        assertEquals(
            List.of(), new SelfReference().findings(
                raw(
                    root,
                    "[[term]]A term.\n\nSee xref:#term[the term]."
                )
            )
        );
        List<Finding> heading = new SelfReference().findings(
            parsed(
                root,
                "[[part]]\n== Part xref:#part[the same part]"
            )
        );
        assertEquals(1, heading.size());
        assertEquals(4, heading.getFirst().span().startLine());
    }

    @Test
    void rejectsAForwardDirectionalReferenceAcrossNeighboringCells(@TempDir Path root) {
        Document document = parsed(root, "|===\n|See xref:#amount[below]. |[[amount]]The amount is fixed.\n|===");
        List<Finding> findings = new ReferenceLocality().findings(document);
        assertEquals(1, findings.size());
        assertEquals(4, findings.getFirst().span().startLine());
        assertEquals(6, findings.getFirst().span().startColumn());
    }

    private static Document parsed(Path root, String body) {
        return raw(root, "= Title\n\n" + body);
    }

    @SneakyThrows
    private static Document raw(Path root, String body) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).model();
    }
}
