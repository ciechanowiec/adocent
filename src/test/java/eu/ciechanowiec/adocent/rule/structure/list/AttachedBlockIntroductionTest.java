package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A colon introduces the first attached presentation, not a later or detached block.
 */
class AttachedBlockIntroductionTest {

    private static final String INTRODUCTION = ". The service validates requests:";

    private static final String TABLE = "[cols=\"1,1\",options=\"header\"]\n|===\n|Name |Value\n|mode |fast\n|===";

    private static final List<String> BLOCKS = List.of(
        TABLE, "image::map.svg[Map]", "[source,text]\n----\nplain output\n----",
        ".Layout\n....\nplain output\n....", "____\nplain quotation\n____",
        "[quote, Clerk]\n____\nplain quotation\n____", "\n____\nplain quotation\n____"
    );

    private static final String POLISH = ". Serwer sprawdza żądania:";

    @ParameterizedTest
    @MethodSource("presentations")
    void acceptsDirectPresentationsInBothLanguages(
        Language language, String introduction, String block, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, introduction + "\n+\n" + block, language));
    }

    private static Stream<Arguments> presentations() {
        return BLOCKS.stream().flatMap(
            block -> Stream.of(
                Arguments.of(Language.ENGLISH, INTRODUCTION, block),
                Arguments.of(Language.POLISH, POLISH, block)
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The service validates requests", "the service validates requests:",
            "The service validates requests,"
        }
    )
    void preservesOtherSentenceFormRequirements(String introduction, @TempDir Path root) {
        assertEquals(1, findings(root, ". " + introduction + "\n+\n" + TABLE, Language.ENGLISH).size());
    }

    @ParameterizedTest
    @MethodSource("detached")
    void rejectsColonsWithoutAnImmediatePresentation(Language language, String after, @TempDir Path root) {
        String introduction = language == Language.POLISH ? POLISH : INTRODUCTION;
        assertEquals(1, findings(root, introduction + after, language).size(), after);
    }

    private static Stream<Arguments> detached() {
        return Stream.of(
            "", "\n\n[cols=\"1,1\"]\n|===\n|Name |Value\n|===", "\n+\nThe service encrypts responses.\n",
            "\n+\n====\nThe service encrypts responses.\n====\n", "\n\n____\nThe service encrypts responses.\n____\n",
            "\n+\n[verse]\n____\nThe service encrypts responses.\n____\n"
        ).flatMap(after -> Stream.of(Arguments.of(Language.ENGLISH, after), Arguments.of(Language.POLISH, after)));
    }

    @Test
    void rejectsAnInterveningParagraphEvenWhenATableFollows(@TempDir Path root) {
        String body = INTRODUCTION + "\n+\nThe service encrypts responses.\n+\n" + TABLE;
        assertEquals(1, findings(root, body, Language.ENGLISH).size());
    }

    @Test
    void acceptsNestedItemsAndCellOwnedItems(@TempDir Path root) {
        String nested = ". The service validates requests.\n." + INTRODUCTION
            + "\n+\n" + TABLE + "\n.. The service encrypts responses.\n. The client encrypts responses.\n";
        assertEquals(List.of(), findings(root, nested, Language.ENGLISH));
        String cell = "[cols=\"a\"]\n|===\na|" + INTRODUCTION + "\n+\n....\noutput\n....\n|===\n";
        assertEquals(List.of(), findings(root, cell, Language.ENGLISH));
    }

    @Test
    @SneakyThrows
    void distinguishesRepeatedIncludedIntroductions(@TempDir Path root) {
        Files.writeString(root.resolve("intro.adoc"), INTRODUCTION + "\n");
        String body = "include::intro.adoc[]\n+\n" + TABLE
            + "\n\n== Another Section\n\ninclude::intro.adoc[]\n+\nThe service encrypts responses.\n";
        List<Finding> findings = findings(root, body, Language.ENGLISH);
        assertEquals(1, findings.size());
        assertEquals(Path.of("intro.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(3, findings.getFirst().span().startColumn());
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, String body, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        return new NumberedParagraphs().findings(parsed);
    }
}
