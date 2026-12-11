package eu.ciechanowiec.adocent.rule.structure.section;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Headings read at the level an include directive's level offset shifts them to, in English and in
 * Polish.
 *
 * <p>A chapter written as a document of its own opens with a document title, and the directive
 * including it under a section asks for an offset that turns that title into a section. The heading
 * rules count levels in the section tree the document renders, so they count the shifted level, and
 * the renderer raises nothing about a document title standing in the body.
 */
class LevelOffsetHeadingsTest {

    private static final String CHAPTER = "chapter.adoc";

    private static final String SLASH = "/";

    private static final Map<Language, String> TITLE = Map.of(
        Language.ENGLISH, "= Guide", Language.POLISH, "= Przewodnik"
    );

    private static final Map<Language, String> PART = Map.of(Language.ENGLISH, "Part", Language.POLISH, "Część");

    private static final Map<Language, String> LAST = Map.of(
        Language.ENGLISH, "Summary", Language.POLISH, "Podsumowanie"
    );

    private static final Map<Language, String> DEEP = Map.of(
        Language.ENGLISH, "Overflow Behavior", Language.POLISH, "Zachowanie przy przepełnieniu"
    );

    private static final Map<Language, String> TEXT = Map.of(
        Language.ENGLISH, "The section explains it.", Language.POLISH, "Sekcja to wyjaśnia."
    );

    /*
     * Each document writes its title and a section before the directive, which includes the chapter
     * under an offset of one. The text is written with a line break marked by a slash.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | = Guide/== Parent/The parent section opens the guide. | = Chapter/The chapter explains it.
            POLISH | = Przewodnik/== Rodzic/Sekcja nadrzędna otwiera przewodnik. | = Rozdział/Rozdział to wyjaśnia.
            """
    )
    void raisesNothingAboutAnIncludedTitleTheOffsetTurnsIntoASection(
        Language language, String document, String chapter, @TempDir Path root
    ) {
        List<RenderDiagnostic> raised = written(root, language, chapter).parsed(including(document))
            .document().reading().diagnostics();
        assertEquals(List.of(), raised);
    }

    /*
     * The included title is a sibling of the section before the directive, so its one subsection is
     * a lone subsection. Read without the offset, the subsection would stand beside the section
     * before the directive, and nothing would be lone.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | = Guide/== Parent/The section opens the guide. | = Chapter/The chapter./== Detail/The detail.
            POLISH | = Przewodnik/== Rodzic/Sekcja otwiera przewodnik. | = Rozdział/Rozdział./== Szczegół/Szczegół.
            """
    )
    void reportsTheLoneSubsectionOfAnIncludedTitle(
        Language language, String document, String chapter, @TempDir Path root
    ) {
        assertEquals(
            List.of(WordingCatalog.carried().text(StructureHeadingMessage.LONE_SUBSECTION, language)), written(
                root, language, chapter
            ).raised(including(document), new LoneSubsection())
        );
    }

    /*
     * A section included under another section by an offset of one is its second subsection, so the
     * subsection written before the directive isn't lone.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | = Guide/== Parent/The parent./=== Only/The only one. | == Second/The section holds the details.
            POLISH | = Przewodnik/== Rodzic/Rodzic./=== Jedyna/Jedyna sekcja. | == Druga/Sekcja zawiera szczegóły.
            """
    )
    void countsAnIncludedSectionAmongTheSubsectionsItIsShiftedInto(
        Language language, String document, String chapter, @TempDir Path root
    ) {
        assertEquals(List.of(), written(root, language, chapter).raised(including(document), new LoneSubsection()));
    }

    /*
     * A heading written four levels deep in the included file is shifted by the offset, so an offset
     * of two, written with a sign or without one, takes it past the cap of five levels, an offset of
     * one leaves it at the cap, and a negative offset lifts it. The heading written after the directive
     * keeps its own depth, since the offset ends with the included lines.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH | +2 | 1
            ENGLISH | 2 | 1
            ENGLISH | +1 | 0
            ENGLISH | -1 | 0
            POLISH | +2 | 1
            POLISH | 2 | 1
            POLISH | +1 | 0
            POLISH | -1 | 0
            """
    )
    void countsTheDepthAnIncludedHeadingIsShiftedTo(Language language, String offset, int count, @TempDir Path root) {
        StructureWorkspace workspace = written(
            root, language, "===== %s/%s".formatted(DEEP.get(language), TEXT.get(language))
        );
        List<String> raised = workspace.messages(
            blocks(
                "%s/== %s/%s/include::chapter.adoc[leveloffset=%s]/== %s/%s".formatted(
                    TITLE.get(language), PART.get(language), TEXT.get(language), offset, LAST.get(language),
                    TEXT.get(language)
                )
            ),
            SectionNesting::new
        );
        assertEquals(
            Collections.nCopies(
                count, WordingCatalog.carried().formatted(StructureHeadingMessage.DEEP_HEADING, language, 6, 5)
            ), raised
        );
    }

    private static String including(String document) {
        return blocks(document) + "include::chapter.adoc[leveloffset=+1]\n";
    }

    /*
     * The text with a blank line after each line marked by a slash, so that each one is a block.
     */
    private static String blocks(String written) {
        return String.join("\n\n", written.split(SLASH)) + "\n\n";
    }

    @SneakyThrows
    private static StructureWorkspace written(Path root, Language language, String chapter) {
        Files.writeString(root.resolve(CHAPTER), blocks(chapter));
        return new StructureWorkspace(root, language);
    }
}
