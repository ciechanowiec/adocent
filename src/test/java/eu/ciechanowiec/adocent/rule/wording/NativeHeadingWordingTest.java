package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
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

/**
 * The language heading rules read only headings owned by the native outer document.
 */
@ParameterizedClass
@EnumSource(Language.class)
class NativeHeadingWordingTest {

    private final Language language;

    NativeHeadingWordingTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"====", "****", "____", "----", "....", "--"})
    void excludesDisplayedHeadingsInBothLanguages(String delimiter, @TempDir Path root) {
        String body = "== Actual Heading\n\n" + delimiter + "\n== How to Sort Packaging\n" + delimiter;
        List<String> actual = new Wording(parsed(root, body, this.language)).headings().stream()
            .map(WordedHeading::wording).toList();
        List<String> expected = List.of("Sample Document", "Actual Heading");
        assertEquals(expected, actual);
    }

    @Test
    void readsATitleWrittenOverAnUnderlineAtTheLevelOfItsUnderline(@TempDir Path root) {
        String body = "Actual Heading\n--------------\n\nText.\n\nDeeper Heading\n~~~~~~~~~~~~~~\n\nText.";
        List<WordedHeading> headings = new Wording(parsed(root, body, this.language)).headings();
        assertEquals(
            List.of("Sample Document", "Actual Heading", "Deeper Heading"),
            headings.stream().map(WordedHeading::wording).toList()
        );
        assertEquals(List.of(1, 2, 3), headings.stream().map(WordedHeading::level).toList());
        assertEquals(List.of(3, 1, 1), headings.stream().map(WordedHeading::column).toList());
    }

    @Test
    void leavesATitleWrittenAsCodeOverAnUnderlineWithoutWording(@TempDir Path root) {
        List<String> actual = new Wording(parsed(root, "`actual`\n--------\n\nText.", this.language)).headings()
            .stream().map(WordedHeading::wording).toList();
        assertEquals(List.of("Sample Document"), actual);
    }

    @Test
    void excludesCellHeadingsAndInactiveBranches(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, """
                == Actual Heading

                ifdef::absent[]
                == Hidden Heading
                endif::[]

                [cols="a"]
                |===
                a|== Cell Heading
                |===\
                """, this.language
        );
        assertEquals(
            List.of("Sample Document", "Actual Heading"),
            new Wording(document).headings().stream().map(WordedHeading::wording).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"////\n= Fake Title\n////\n= Actual Title", "// A comment\n\n= Actual Title",
            "=\tActual Title", ":name: Actual\n= {name} Title"}
    )
    @SneakyThrows
    void bindsTheNativeTitleToItsActualSourceLine(String header, @TempDir Path root) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, header + "\n\nText.");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.verified(input).orElseThrow(), this.language
        ).parsed();
        assertEquals(header.lines().count(), document.facts().headings().getFirst().position());
        assertEquals(1, new Wording(document).headings().size());
    }

    @Test
    @SneakyThrows
    void retainsTheOriginalIncludedHeadingLocation(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "== Why Collection\n\nText.");
        ParsedDocument document = parsed(root, "include::part.adoc[]", this.language);
        WordedHeading heading = new Wording(document).headings().getLast();
        assertEquals(Path.of("part.adoc"), heading.written().path());
        assertEquals(1, heading.written().number());
        assertEquals("Why Collection", heading.wording());
    }

    @Test
    @SneakyThrows
    void preservesTheGenuineTitleBesideAnIdenticalDisplayedTitle(@TempDir Path root) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= How to Sort Packaging\n\n== Examples\n\n====\n= How to Sort Packaging\n====");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(
            repository, repository.verified(input).orElseThrow(), this.language
        ).parsed();
        assertEquals(
            List.of("How to Sort Packaging", "Examples"),
            new Wording(document).headings().stream().map(WordedHeading::wording).toList()
        );
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Sample Document\n\n" + body);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.verified(input).orElseThrow(), language).parsed();
    }
}
