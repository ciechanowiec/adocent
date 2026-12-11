package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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

@ParameterizedClass
@EnumSource(Language.class)
class ReferenceTargetBoundariesTest {

    private final Language language;

    ReferenceTargetBoundariesTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.test/other.adoc#part", "other\n.adoc#part", "other.html#part"})
    void leavesUnsupportedAddressesUnassessed(String address, @TempDir Path root) {
        ParsedDocument document = parsed(root, "See xref:" + address + "[the part].");
        assertEquals(List.of(), document.facts().structure().references().documents());
        assertEquals(List.of(), new SectionReferenceQualifier().findings(document));
    }

    @Test
    @SneakyThrows
    void doesNotReadAReferencedSymbolicLink(@TempDir Path root) {
        Files.writeString(root.resolve("other.adoc"), "= Other\n\n[[part]]\n== Part\n");
        Files.createSymbolicLink(root.resolve("linked.adoc"), Path.of("other.adoc"));
        ParsedDocument document = parsed(root, "See xref:linked.adoc#part[Part].");
        assertEquals(List.of(), document.facts().structure().references().documents());
        assertEquals(List.of(), new SectionReferenceQualifier().findings(document));
    }

    @Test
    void resolvesAnExplicitAddressOfTheCurrentDocumentWithoutAnotherAssessment(@TempDir Path root) {
        ParsedDocument document = parsed(root, "[[part]]\n== Part\n\nSee xref:document.adoc#part[the part].");
        assertEquals(List.of(), document.facts().structure().references().documents());
        assertEquals(1, new SelfReference().findings(document).size());
    }

    @Test
    @SneakyThrows
    void distinguishesAWholeDocumentFromItsGeneratedSectionTarget(@TempDir Path root) {
        Files.writeString(root.resolve("other.adoc"), "= Other\n\n== Part\n");
        ParsedDocument document = parsed(
            root, this.language == Language.ENGLISH
                ? "See xref:other.adoc[Other] and the section xref:other.adoc#_part[]."
                : "Zobacz xref:other.adoc[Other] oraz sekcję xref:other.adoc#_part[]."
        );
        assertEquals(1, document.facts().structure().references().documents().size());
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
        ParsedDocument document = parsed(root, "|===\n|See xref:#amount[below]. |[[amount]]The amount is fixed.\n|===");
        List<Finding> findings = new ReferenceLocality().findings(document);
        assertEquals(1, findings.size());
        assertEquals(4, findings.getFirst().span().startLine());
        assertEquals(6, findings.getFirst().span().startColumn());
    }

    private ParsedDocument parsed(Path root, String body) {
        return raw(root, "= Title\n\n" + body);
    }

    @SneakyThrows
    private ParsedDocument raw(Path root, String body) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
