package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.BodyParagraph;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NativeTaskEvaluationTest {

    private static final int SIMPLE_END = 11;

    @Test
    void retainsTheDecisiveReaderComplementAfterWrapping(@TempDir Path root) {
        String wording = "It's simple\nfor you to complete the task.";
        List<Finding> original = found(root, wording);
        assertEquals(1, original.size());
        assertEquals(new SourceSpan(Path.of("README.adoc"), 3, 6, 3, SIMPLE_END), original.getFirst().span());
        assertEquals(List.of(), found(root, wording.replace("for you", "in structure for you")));
        assertEquals(original, found(root, wording));
    }

    @Test
    @SneakyThrows
    void readsTheLongFinalColumnAcrossAnIncludeBeforeDecidingThePredicate(@TempDir Path root) {
        String tail = "for you to complete the task.";
        Files.writeString(root.resolve("tail.adoc"), tail + "\n");
        String wording = "It's simple\ninclude::tail.adoc[]";
        Document document = PatronizingTest.parsed(root, wording);
        BodyParagraph body = document.markup().structure().orElseThrow().references().paragraphs().getFirst();
        assertEquals(tail.length(), body.lastColumn());
        assertTrue(body.lastColumn() > body.paragraph().span().endColumn());
        assertEquals(
            List.of(new SourceSpan(Path.of("README.adoc"), 3, 6, 3, SIMPLE_END)),
            new Patronizing().findings(document).stream().map(Finding::span).toList()
        );
        Files.writeString(root.resolve("tail.adoc"), "in structure for you to complete the task.\n");
        assertEquals(List.of(), found(root, wording));
        Files.writeString(root.resolve("tail.adoc"), tail + "\n");
        assertEquals(new Patronizing().findings(document), found(root, wording));
    }

    @Test
    @SneakyThrows
    void keepsRepeatedIncludeOccurrencesSeparateWhenTheirPolarityDiffers(@TempDir Path root) {
        Files.writeString(root.resolve("label.adoc"), "simple\n");
        String wording = """
            It's
            include::label.adoc[]
            for you to complete the task.

            It's not
            include::label.adoc[]
            for you to complete the task.""";
        Document document = PatronizingTest.parsed(root, wording);
        List<BodyParagraph> paragraphs = document.markup().structure().orElseThrow().references().paragraphs();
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
        List<String> lines = wording.lines().toList();
        int index = lines.indexOf(lines.stream().filter(line -> line.contains("simple")).findFirst().orElseThrow());
        int column = lines.get(index).indexOf("simple") + 1;
        assertEquals(1, findings.size());
        assertEquals(
            new SourceSpan(Path.of("README.adoc"), index + 3, column, index + 3, column + 5),
            findings.getFirst().span()
        );
    }

    private static List<Finding> found(Path root, String wording) {
        return new Patronizing().findings(PatronizingTest.parsed(root, wording));
    }
}
