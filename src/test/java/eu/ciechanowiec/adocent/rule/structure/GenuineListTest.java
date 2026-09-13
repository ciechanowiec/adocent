package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Genuine fragments distinguished from prose through observable structure rather than clause guesses.
 */
class GenuineListTest {

    private static final int COMMENTED_LAST_ITEM = 18;

    private static final GenuineList RULE = new GenuineList(new Vocabulary(Set.of()));

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The fee includes:%n%n. materials,%n. lunch.",
            "The fee includes:%n%n. English translations,%n. Polish translations.",
            "The fee includes:%n%n. UNESCO publications,%n. Quorin manuals.",
            "The fee includes:%n%n. `UNESCO` Publications,%n. _Layout_,%n. \"Copy\" Text.",
            "The terms govern delivery.%n%n. The supplier prepares the parcel.%n. The carrier delivers it.",
            "The fee includes:%n%n. the supplier prepares the materials,%n. the carrier delivers them.",
            "The fee includes:%n%n. materials,footnote:[A sentence. Another sentence.]%n. lunch.",
            "The fee includes:%n%n. materials:%n.. paper,%n.. pens.%n. lunch.",
            "The fee includes:%n%n. a 2.5 m cable,%n. a case.",
            "[quote]%n____%nThe fee includes:%n%n. Materials.%n. Lunch.%n____",
            "[quote]%n--%nThe fee includes:%n%n. Materials.%n. Lunch.%n--",
            "[source,asciidoc]%n----%nThe fee includes:%n%n. Materials.%n. Lunch.%n----"
        }
    )
    void acceptsSupportedFormsAndConservativeBoundaries(String body, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, body.formatted(), Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The fee includes:%n%n. materials.%n. lunch.",
            "The fee includes:%n%n. materials,%n. lunch,",
            "The fee includes%n%n. materials,%n. lunch.",
            "The fee includes:%n%n. materials. They arrive early.%n. lunch.",
            "The fee includes:%n%n. materials,%n+%nThey arrive early.%n. lunch.",
            "The fee includes:%n%n. Materials,%n. lunch.",
            "The fee includes:%n%n. materials:%n. lunch.",
            "The fee includes:%n%n. materials:%n. lunch:%n.. soup,%n.. bread.",
            "The fee includes:%n%n. `compile`%n. `build`."
        }
    )
    void rejectsClearFormattingDefects(String body, @TempDir Path root) {
        assertEquals(1, RULE.findings(parsed(root, body.formatted(), Language.ENGLISH)).size());
    }

    @Test
    void acceptsPolishNamesAndFragments(@TempDir Path root) {
        assertEquals(
            List.of(), RULE.findings(
                parsed(
                    root,
                    "Wyjazd obejmuje:\n\n. Warszawę,\n. Kraków,\n. materiały.", Language.POLISH
                )
            )
        );
    }

    @Test
    void rejectsCapitalizedPolishCommonWords(@TempDir Path root) {
        List<Finding> found = RULE.findings(
            parsed(
                root,
                "Opłata obejmuje:\n\n. Materiały,\n. obiad.", Language.POLISH
            )
        );
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("lowercase"));
    }

    @Test
    void acceptsVocabularyFixedCase(@TempDir Path root) {
        GenuineList named = new GenuineList(new Vocabulary(Set.of("Materials")));
        assertEquals(
            List.of(), named.findings(
                parsed(
                    root,
                    "The products include:\n\n. Materials,\n. manuals.", Language.ENGLISH
                )
            )
        );
    }

    @Test
    void readsStandaloneTableCellsSeparately(@TempDir Path root) {
        Document document = parsed(
            root,
            """
                [cols="a,a"]
                |===
                a|
                The fee includes:

                . materials,
                . lunch.
                a|
                The fee includes:

                . transport,
                . accommodation,
                |===
                """, Language.ENGLISH
        );
        List<Finding> found = RULE.findings(document);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("final fragment"));
    }

    @Test
    void retainsItemsAfterCommentsInsideATableCell(@TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, commentedCell("."), Language.ENGLISH)));
    }

    @Test
    void reportsTheActualLastItemAfterComments(@TempDir Path root) {
        List<Finding> found = RULE.findings(parsed(root, commentedCell(","), Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(COMMENTED_LAST_ITEM, found.getFirst().span().startLine());
    }

    private static String commentedCell(String ending) {
        return """
            [cols="a,1"]
            |===
            a|
            The fee includes:

            [.genuine-list]
            // A note about the inventory
            // A second note about the inventory
            . paper,
            . pens,
            . books,
            . clips,
            . envelopes,
            . folders%s
            |6
            |===
            """.formatted(ending);
    }

    @Test
    @SneakyThrows
    void retainsTheIncludedSourceLocation(@TempDir Path root) {
        Files.writeString(root.resolve("items.adoc"), "The fee includes:\n\n. Materials,\n. lunch.");
        List<Finding> found = RULE.findings(parsed(root, "include::items.adoc[]", Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(Path.of("items.adoc"), found.getFirst().span().path());
        assertEquals(3, found.getFirst().span().startLine());
    }

    @Test
    @SneakyThrows
    void doesNotBorrowANestedIntroductionFromAnotherFile(@TempDir Path root) {
        Files.writeString(
            root.resolve("first.adoc"),
            "== First Set\n\nThe fee includes:\n\n. materials:\n. lunch.\n"
        );
        Files.writeString(
            root.resolve("second.adoc"),
            "== Second Set\n\nThe fee includes:\n\n. materials:\n.. paper,\n.. pens.\n. lunch.\n"
        );
        List<Finding> found = RULE.findings(
            parsed(
                root,
                "include::first.adoc[]\n\ninclude::second.adoc[]", Language.ENGLISH
            )
        );
        assertEquals(1, found.size());
        assertEquals(Path.of("first.adoc"), found.getFirst().span().path());
    }

    @SneakyThrows
    private static Document parsed(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n== Section\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).model();
    }
}
