package eu.ciechanowiec.adocent.rule.prose.fluff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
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
class NativeTaskEvaluationTest {

    private final Language language;

    NativeTaskEvaluationTest(Language language) {
        this.language = language;
    }

    @Test
    void retainsTheDecisiveReaderComplementAfterWrapping(@TempDir Path root) {
        String wording = "It's simple\nfor you to complete the task.";
        List<Finding> original = found(root, wording);
        assertEquals(1, original.size());
        assertEquals(
            new SourceSpan(Path.of("README.adoc"), 3, this.column(), 3, this.column() + 5), original.getFirst().span()
        );
        assertEquals(List.of(), found(root, wording.replace("for you", "in structure for you")));
        assertEquals(original, found(root, wording));
    }

    @Test
    @SneakyThrows
    void readsTheLongFinalColumnAcrossAnIncludeBeforeDecidingThePredicate(@TempDir Path root) {
        String tail = "for you to complete the task.";
        Files.writeString(root.resolve("tail.adoc"), this.nativeText(tail) + "\n");
        String wording = "It's simple\ninclude::tail.adoc[]";
        ParsedDocument document = this.parsed(root, wording);
        BodyParagraph body = document.facts().structure().references().paragraphs().getFirst();
        assertEquals(this.nativeText(tail).length(), body.lastColumn());
        assertTrue(body.lastColumn() > body.paragraph().span().endColumn());
        assertEquals(
            List.of(new SourceSpan(Path.of("README.adoc"), 3, this.column(), 3, this.column() + 5)),
            new Patronizing().findings(document).stream().map(Finding::span).toList()
        );
        Files.writeString(root.resolve("tail.adoc"), this.nativeText("in structure for you to complete the task.\n"));
        assertEquals(List.of(), found(root, wording));
        Files.writeString(root.resolve("tail.adoc"), this.nativeText(tail) + "\n");
        assertEquals(new Patronizing().findings(document), found(root, wording));
    }

    @Test
    @SneakyThrows
    void keepsRepeatedIncludeOccurrencesSeparateWhenTheirPolarityDiffers(@TempDir Path root) {
        Files.writeString(root.resolve("label.adoc"), this.nativeText("simple\n"));
        String wording = """
            It's
            include::label.adoc[]
            for you to complete the task.

            It's not
            include::label.adoc[]
            for you to complete the task.""";
        ParsedDocument document = this.parsed(root, wording);
        List<BodyParagraph> paragraphs = document.facts().structure().references().paragraphs();
        assertEquals(2, paragraphs.size());
        assertTrue(paragraphs.getFirst().position() < paragraphs.getLast().position());
        assertEquals(
            List.of(new SourceSpan(Path.of("label.adoc"), 1, 1, 1, 6)),
            new Patronizing().findings(document).stream().map(Finding::span).toList()
        );
        List<Finding> both = found(root, wording.replace("It's not", "It's"));
        assertEquals(2, both.size());
        assertEquals(both.getFirst().span(), both.getLast().span());
        assertEquals(List.of(), found(root, wording.replace("It's\n", "It's not\n")));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "It's simple\n\nfor you to complete the task.",
            ". It's simple\n. for you to complete the task.",
            "[cols=\"1,1\"]\n|===\n|It's simple |for you to complete the task.\n|===",
            "It's simple\n`in structure`\nfor you to complete the task.",
            "It's simple\n// not an affirmative claim\nfor you to complete the task.",
            "[quote]\n____\nIt's simple for you to complete the task.\n____"
        }
    )
    void neverJoinsIndependentNativeOwnersOrProtectedMaterial(String wording, @TempDir Path root) {
        assertEquals(List.of(), found(root, wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". It's simple for you to complete the task.\n. Read the instructions.",
            "NOTE: It's simple for you to complete the task.",
            "[cols=\"1,1\"]\n|===\n|It's simple for you to complete the task. |Read the instructions.\n|===",
            ". Read the instructions.\n+\nIt's simple for you to complete the task."
        }
    )
    void retainsEachSupportedNativeOwnerAndItsPhysicalAdjective(String wording, @TempDir Path root) {
        List<Finding> findings = found(root, wording);
        List<String> lines = this.nativeText(wording).lines().toList();
        int index = lines.indexOf(
            lines.stream().filter(line -> line.contains(this.nativeText("simple"))).findFirst().orElseThrow()
        );
        int column = lines.get(index).indexOf(this.nativeText("simple")) + 1;
        assertEquals(1, findings.size());
        assertEquals(
            new SourceSpan(Path.of("README.adoc"), index + 3, column, index + 3, column + 5),
            findings.getFirst().span()
        );
    }

    private List<Finding> found(Path root, String wording) {
        return new Patronizing().findings(this.parsed(root, wording));
    }

    private int column() {
        return this.nativeText("It's ").length() + 1;
    }

    private String nativeText(String text) {
        return this.language == Language.ENGLISH ? text : text.replace("It's not", "Zadanie nie jest")
            .replace("It's", "Zadanie jest").replace("simple", "proste")
            .replace("for you to complete the task", "do wykonania dla użytkownika")
            .replace("in structure", "pod względem budowy");
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String text) {
        Path input = root.resolve("README.adoc");
        Files.writeString(input, "= Example\n\n" + this.nativeText(text) + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
