package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Genuine fragments distinguished from prose through observable structure rather than clause guesses.
 */
class GenuineListTest {

    private static final int COMMENTED_LAST_ITEM = 18;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The fee includes:%n%n. materials,%n. lunch.",
            "The fee includes:%n%n. English translations,%n. Polish translations.",
            "The fee includes:%n%n. UNESCO publications,%n. Quorin manuals.",
            "The fee includes:%n%n. `UNESCO` Publications,%n. _Layout_,%n. \"Copy\" Text.",
            "The terms govern delivery.%n%n. The supplier prepares the parcel.%n. The carrier delivers it.",
            "The fee includes:%n%n. materials,footnote:[A sentence. Another sentence.]%n. lunch.",
            "The fee includes:%n%n. a 2.5 m cable,%n. a case.",
            "[quote]%n____%nThe fee includes:%n%n. Materials.%n. Lunch.%n____",
            "[quote]%n--%nThe fee includes:%n%n. Materials.%n. Lunch.%n--",
            "[source,asciidoc]%n----%nThe fee includes:%n%n. Materials.%n. Lunch.%n----"
        }
    )
    void acceptsSupportedFormsAndConservativeBoundaries(String body, @TempDir Path root) {
        assertEquals(List.of(), rule().findings(parsed(root, body.formatted(), Language.ENGLISH)));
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
        assertEquals(1, rule().findings(parsed(root, body.formatted(), Language.ENGLISH)).size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"the supplier prepares the materials", "the client terminates the contract"})
    void acceptsClauseItemsThatFinishTheIntroduction(String clause, @TempDir Path root) {
        ParsedDocument document = parsed(
            root, "The agreement ends when one of the following events happens:\n\n. " + clause
                + ",\n. the deadline passes.", Language.ENGLISH
        );
        assertEquals(List.of(), rule().findings(document));
        assertEquals(List.of(), new NumberedParagraphs().findings(document));
    }

    @Test
    void retainsAZeroRelativeNounPhrase(@TempDir Path root) {
        assertEquals(
            List.of(), rule().findings(
                parsed(root, "The fee includes:\n\n. the materials participants receive,\n. lunch.", Language.ENGLISH)
            )
        );
    }

    @Test
    void acceptsPolishNamesAndFragments(@TempDir Path root) {
        assertEquals(
            List.of(), rule().findings(
                parsed(
                    root,
                    "Wyjazd obejmuje:\n\n. Warszawę,\n. Kraków,\n. materiały.", Language.POLISH
                )
            )
        );
    }

    @Test
    void rejectsCapitalizedPolishCommonWords(@TempDir Path root) {
        List<Finding> found = rule().findings(
            parsed(
                root,
                "Opłata obejmuje:\n\n. Materiały,\n. obiad.", Language.POLISH
            )
        );
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("małą literą"));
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
        ParsedDocument document = parsed(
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
        List<Finding> found = rule().findings(document);
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("final fragment"));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = ';', textBlock = """
            ENGLISH; . materials: |. lunch:%n.. soup,%n.. bread.; end this final fragment with '.'
            POLISH; . materiały: |. obiad:%n.. zupa,%n.. chleb.; zakończ ten ostatni fragment znakiem '.'
            """, quoteCharacter = '`'
    )
    void doesNotBorrowANestedListFromACellOnTheSameLine(
        Language language, String cells, String ending, @TempDir Path root
    ) {
        String table = "[cols=\"a,a\"]%n|===%n|" + cells + "%n|===";
        List<Finding> found = rule().findings(parsed(root, table.formatted(), language));
        assertEquals(
            List.of(true, false), found.stream().map(finding -> finding.message().contains(ending)).toList()
        );
    }

    @Test
    void retainsItemsAfterCommentsInsideATableCell(@TempDir Path root) {
        assertEquals(List.of(), rule().findings(parsed(root, commentedCell("."), Language.ENGLISH)));
    }

    @Test
    void reportsTheActualLastItemAfterComments(@TempDir Path root) {
        List<Finding> found = rule().findings(parsed(root, commentedCell(","), Language.ENGLISH));
        assertEquals(1, found.size());
        assertEquals(COMMENTED_LAST_ITEM, found.getFirst().span().startLine());
    }

    private static GenuineList rule() {
        return new GenuineList(new Vocabulary(Set.of()));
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
        List<Finding> found = rule().findings(parsed(root, "include::items.adoc[]", Language.ENGLISH));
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
            "== Second Set\n\nThe fee includes:\n\n. materials:\n.. paper,\n.. pens,\n. lunch.\n"
        );
        List<Finding> found = rule().findings(
            parsed(
                root,
                "include::first.adoc[]\n\ninclude::second.adoc[]", Language.ENGLISH
            )
        );
        assertEquals(1, found.size());
        assertEquals(Path.of("first.adoc"), found.getFirst().span().path());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\n== Section\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {"ENGLISH|We invited Noël. I accepted.", "POLISH|To jest kłam. Raport jest gotowy."}
    )
    void countsBothSentencesOfAnItemWhoseFirstEndsAfterAnAccentedLetter(
        Language language, String item, @TempDir Path root
    ) {
        ParsedDocument document = parsed(root, ". " + item, language);
        assertEquals(
            2, new ListWording(document).sentences(
                document.document().body().listItems().getFirst().header().orElseThrow()
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "footnote:[A note. Another note.]"})
    @SneakyThrows
    void keepsWholeNativeSentencesAcrossIncludedFiles(String citation, @TempDir Path root) {
        Files.writeString(root.resolve("first.adoc"), ". Participants" + citation + "\n");
        Files.writeString(root.resolve("second.adoc"), ". Visitors\n");
        ParsedDocument document = parsed(
            root,
            "include::first.adoc[]\nreceive materials.\ninclude::second.adoc[]\nreceive leaflets.", Language.ENGLISH
        );
        assertEquals(
            List.of("Participants" + citation + " receive materials.", "Visitors receive leaflets."),
            document.document().body().listItems().stream().map(item -> item.header().orElseThrow().text()).toList()
        );
        assertEquals(
            "Participants receive materials.", new ListWording(document)
                .of(document.document().body().listItems().getFirst().header().orElseThrow()).strip().replaceAll(
                    "\\s+", " "
                )
        );
        assertEquals(List.of(), rule().findings(document));
        assertEquals(List.of(), new NumberedParagraphs().findings(document));
    }

    @ParameterizedTest
    @CsvSource({"participants, materials.", "Participants, materials"})
    @SneakyThrows
    void checksSentenceFormBeyondTheClippedSourceSpan(String subject, String object, @TempDir Path root) {
        Files.writeString(root.resolve("first.adoc"), ". " + subject + "\n");
        Files.writeString(root.resolve("second.adoc"), ". Visitors\n");
        ParsedDocument document = parsed(
            root,
            "include::first.adoc[]\nreceive " + object + "\ninclude::second.adoc[]\nreceive leaflets.", Language.ENGLISH
        );
        assertEquals(List.of(), rule().findings(document));
        assertEquals(
            List.of("first.adoc:1:3"), new NumberedParagraphs().findings(document).stream()
                .map(
                    finding -> finding.span().path() + ":" + finding.span().startLine() + ":" + finding.span()
                        .startColumn()
                ).toList()
        );
    }
}
