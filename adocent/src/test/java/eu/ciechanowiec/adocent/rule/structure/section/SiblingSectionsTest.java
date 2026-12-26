package eu.ciechanowiec.adocent.rule.structure.section;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The cap on the subsections one section holds, in English and in Polish.
 *
 * <p>Every scenario is written once and read in both languages, so the two keep the same depth. The
 * headings are numbered so that no two siblings share a title.
 */
@ParameterizedClass
@CsvSource({"ENGLISH, Guide, Topic, Part", "POLISH, Przewodnik, Temat, Część"})
class SiblingSectionsTest {

    private static final int CAP = 10;

    /*
     * The chapters of each part of a book are numbered from a multiple of this step, so that no two
     * chapters of the book share a title.
     */
    private static final int CHAPTER_STEP = 100;

    private static final String BLANK = "\n\n";

    private static final String SECTION = "==";

    private static final String SUBSECTION = "===";

    private static final String NESTED = "====";

    private static final String BOOK = ":doctype: book";

    private static final String CHAPTER = "chapter.adoc";

    private final Language language;

    private final String article;

    private final String book;

    private final String topic;

    private final String part;

    @TempDir
    private Path root;

    SiblingSectionsTest(Language language, String title, String topic, String part) {
        this.language = language;
        this.article = "= " + title;
        this.book = this.article + "\n" + BOOK;
        this.topic = topic;
        this.part = part;
    }

    @Test
    void acceptsASectionHoldingExactlyTheCap() {
        assertEquals(List.of(), this.messages(this.document(this.article, this.parent(1, CAP))));
    }

    @Test
    void reportsASectionHoldingOneSubsectionAboveTheCap() {
        assertEquals(
            List.of(this.expected(CAP + 1, CAP)), this.messages(this.document(this.article, this.parent(1, CAP + 1)))
        );
    }

    /*
     * The finding names the section that holds the subsections, so it stands at that section's
     * heading rather than at the subsection that crosses the cap.
     */
    @Test
    void reportsTheFindingAtTheHeadingOfTheSectionHoldingTheSubsections() {
        String text = this.document(this.article, this.parent(1, 2), this.parent(2, CAP + 1));
        int written = text.lines().toList().indexOf(this.headings(SECTION, 2, 1)) + 1;
        List<Integer> reported = this.workspace().findings(text, SiblingSections::new).stream()
            .map(Finding::span)
            .map(SourceSpan::startLine)
            .toList();
        assertEquals(List.of(written), reported);
    }

    /*
     * The top-level sections of an article and the chapters of a book without parts are what the
     * table of contents lists first, so a document may hold more of them than the cap.
     */
    @ParameterizedTest
    @ValueSource(strings = {"", BOOK})
    void leavesWhatTheTableOfContentsListsFirstUncounted(String doctype) {
        String header = this.article + (doctype.isEmpty() ? "" : "\n" + doctype);
        assertEquals(List.of(), this.messages(this.document(header, this.headings(SECTION, 1, CAP + 5))));
    }

    /*
     * The parts of a book are what its table of contents lists first, so a book may hold more of
     * them than the cap. Each part holds two chapters of its own.
     */
    @Test
    void leavesThePartsOfABookUncounted() {
        String[] parts = IntStream.rangeClosed(1, CAP + 2)
            .mapToObj(number -> this.part(number, 2))
            .toArray(String[]::new);
        assertEquals(List.of(), this.messages(this.document(this.book, parts)));
    }

    @Test
    void countsTheChaptersOfOnePartOfABook() {
        assertEquals(
            List.of(this.expected(CAP + 1, CAP)),
            this.messages(this.document(this.book, this.part(1, CAP + 1), this.part(2, 2)))
        );
    }

    /*
     * A glossary and a bibliography are sections of their own, so they count among the subsections
     * of the section holding them, nine ordinary subsections and the two of them making eleven.
     */
    @Test
    void countsSpecialSectionsAmongTheSubsections() {
        String special = """
            [glossary]
            === Glossary

            [bibliography]
            === Bibliography""";
        assertEquals(
            List.of(this.expected(CAP + 1, CAP)),
            this.messages(this.document(this.article, this.parent(1, CAP - 1), special))
        );
    }

    @Test
    void leavesDiscreteHeadingsUncounted() {
        String discrete = String.join(
            BLANK, IntStream.rangeClosed(1, 3)
                .mapToObj(number -> "[discrete]\n" + this.headings(SUBSECTION, CAP + number, 1))
                .toList()
        );
        assertEquals(List.of(), this.messages(this.document(this.article, this.parent(1, CAP), discrete)));
    }

    /*
     * Each subsection holds two subsections of its own, so the section holds thirty sections below
     * it, but only the ten written directly under it are its subsections.
     */
    @Test
    void countsOnlyTheSubsectionsWrittenDirectlyUnderASection() {
        List<String> nested = IntStream.rangeClosed(1, CAP)
            .mapToObj(number -> this.headings(SUBSECTION, number, 1) + BLANK + this.headings(NESTED, number * 2, 2))
            .toList();
        String text = this.document(this.article, this.headings(SECTION, 1, 1), String.join(BLANK, nested));
        assertEquals(List.of(), this.messages(text));
    }

    /*
     * The first section holds twelve subsections, and the first subsection of the second section
     * holds eleven of its own, so each is reported with its own count, in the order they are written.
     */
    @Test
    void reportsEveryOverfullSectionWithItsOwnCount() {
        String deep = String.join(
            BLANK, this.headings(SECTION, 2, 1), this.headings(SUBSECTION, 1, 1),
            this.headings(NESTED, 1, CAP + 1), this.headings(SUBSECTION, 2, 1)
        );
        assertEquals(
            List.of(this.expected(CAP + 2, CAP), this.expected(CAP + 1, CAP)),
            this.messages(this.document(this.article, this.parent(1, CAP + 2), deep))
        );
    }

    /*
     * The included file writes five top-level sections after a section holding six subsections. An
     * offset of one shifts them under that section, which then holds eleven. Without an offset they
     * stand beside it at the top level, where they aren't counted.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            leveloffset=+1 | 1
            ''             | 0
            """
    )
    @SneakyThrows
    void countsTheSectionsAnIncludeDirectiveShiftsUnderASection(String attributes, int count) {
        Files.writeString(this.root.resolve(CHAPTER), this.headings(SECTION, CAP, 5) + "\n");
        String directive = "include::%s[%s]".formatted(CHAPTER, attributes);
        assertEquals(
            Collections.nCopies(count, this.expected(CAP + 1, CAP)),
            this.messages(this.document(this.article, this.parent(1, CAP - 4), directive))
        );
    }

    @Test
    void readsTheCapFromTheConfiguration() {
        String settings = """
            rules:
              Structure.SiblingSections:
                max: 3
            """;
        assertEquals(
            List.of(this.expected(4, 3)),
            this.workspace().messages(settings, this.document(this.article, this.parent(1, 4)), SiblingSections::new)
        );
        assertEquals(
            List.of(),
            this.workspace().messages(settings, this.document(this.article, this.parent(1, 3)), SiblingSections::new)
        );
    }

    private List<String> messages(String text) {
        return this.workspace().messages(text, SiblingSections::new);
    }

    private String expected(int count, int cap) {
        return WordingCatalog.carried().formatted(StructureHeadingMessage.MANY_SUBSECTIONS, this.language, count, cap);
    }

    /*
     * The header, then each block with a blank line after it.
     */
    private String document(String header, String... blocks) {
        return header + BLANK + String.join(BLANK, blocks) + "\n";
    }

    /*
     * A section and the given number of subsections under it, numbered from one.
     */
    private String parent(int number, int subsections) {
        return this.headings(SECTION, number, 1) + BLANK + this.headings(SUBSECTION, 1, subsections);
    }

    /*
     * A part of a book and the given number of chapters under it.
     */
    private String part(int number, int chapters) {
        return "= %s %d%s%s".formatted(
            this.part, number, BLANK, this.headings(SECTION, number * CHAPTER_STEP, chapters)
        );
    }

    /*
     * The given number of headings at one level, numbered from the given number, with a blank line
     * between each two.
     */
    private String headings(String marks, int from, int count) {
        return String.join(
            BLANK, IntStream.range(from, from + count)
                .mapToObj(number -> "%s %s %d".formatted(marks, this.topic, number))
                .toList()
        );
    }

    private StructureWorkspace workspace() {
        return new StructureWorkspace(this.root, this.language);
    }
}
