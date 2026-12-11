package eu.ciechanowiec.adocent.rule.structure.section;

import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.BLANK;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.DEEPEST;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.MINOR;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.NESTED;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.SECTION;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.SMALLEST;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.SUBSECTION;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.WEIGHT;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How the proportion rule weighs sections and where it reports, in English and in Polish.
 *
 * <p>Every scenario is written once and read in both languages, so the two keep the same depth.
 */
@ParameterizedClass
@CsvSource({"ENGLISH, = Guide, path, Topic", "POLISH, = Przewodnik, ścieżka, Temat"})
class DominantSubsectionWeightTest {

    private static final String CHAPTER = "chapter.adoc";

    private final DominantOutline outline;

    @TempDir
    private Path root;

    DominantSubsectionWeightTest(Language language, String header, String word, String topic) {
        this.outline = new DominantOutline(language, header, word, topic);
    }

    @Test
    void comparesTheTopLevelSectionsOfTheDocument() {
        DominantOutline written = this.outline;
        String dominant = String.join(
            BLANK, written.heading(SECTION, 3), written.heading(SUBSECTION, 4), written.words(WEIGHT / 2),
            written.heading(SUBSECTION, 5), written.words(WEIGHT / 2)
        );
        String text = written.document(
            written.heading(SECTION, 1) + BLANK + written.words(MINOR),
            written.heading(SECTION, 2) + BLANK + written.words(SMALLEST), dominant
        );
        assertEquals(List.of(written.expected(WEIGHT, MINOR)), this.messages(text));
    }

    /*
     * The finding names the subsection that outweighs its siblings, so it stands at that subsection's
     * heading rather than at the heading of its parent.
     */
    @Test
    void reportsTheFindingAtTheHeadingOfTheLargestSubsection() {
        DominantOutline written = this.outline;
        String text = written.parent(written.minor(1, MINOR), written.minor(2, SMALLEST), written.dominant(WEIGHT));
        int line = text.lines().toList().indexOf(written.heading(SUBSECTION, 3)) + 1;
        List<Integer> reported = this.workspace().findings(text, DominantSubsection::new).stream()
            .map(Finding::span)
            .map(SourceSpan::startLine)
            .toList();
        assertEquals(List.of(line), reported);
    }

    /*
     * The words of the sections nested two levels below the largest subsection count toward it, and an
     * empty section among them adds nothing.
     */
    @Test
    void weighsEverySectionNestedInTheLargestSubsection() {
        DominantOutline written = this.outline;
        String deep = String.join(
            BLANK, written.heading(SUBSECTION, 3), written.heading(NESTED, 4), written.heading(DEEPEST, 5),
            written.words(WEIGHT / 2), written.heading(DEEPEST, 6), written.words(WEIGHT / 2),
            written.heading(NESTED, 7)
        );
        assertEquals(
            List.of(written.expected(WEIGHT, MINOR)),
            this.messages(written.parent(written.minor(1, MINOR), written.minor(2, SMALLEST), deep))
        );
    }

    /*
     * A code listing is not prose, so the listing below would carry the subsection past the floor if
     * it were counted.
     */
    @Test
    void leavesTheWordsOfACodeListingUncounted() {
        DominantOutline written = this.outline;
        String listing = "----\n" + written.words(WEIGHT) + "\n----";
        String dominant = String.join(
            BLANK, written.heading(SUBSECTION, 3), written.heading(NESTED, 4), listing, written.words(WEIGHT / 2),
            written.heading(NESTED, 5), written.words(WEIGHT / 2 - 1)
        );
        assertEquals(
            List.of(),
            this.messages(written.parent(written.minor(1, SMALLEST), written.minor(2, SMALLEST), dominant))
        );
    }

    /*
     * An anchor or an attribute list written above a heading belongs to the section, so the section is
     * still weighed from its heading.
     */
    @Test
    void weighsSectionsWithAnchorsAndAttributesAboveTheirHeadings() {
        DominantOutline written = this.outline;
        String text = written.parent(
            "[[first]]\n" + written.minor(1, MINOR), "[[second]]\n" + written.minor(2, SMALLEST),
            "[#third.role]\n" + written.dominant(WEIGHT)
        );
        assertEquals(List.of(written.expected(WEIGHT, MINOR)), this.messages(text));
    }

    /*
     * The two subsections of the largest subsection are written in an included file, which the rule
     * weighs where it renders.
     */
    @Test
    @SneakyThrows
    void weighsTheSectionsAnIncludeDirectiveBringsIn() {
        DominantOutline written = this.outline;
        String nested = String.join(
            BLANK, written.heading(NESTED, 4), written.words(WEIGHT / 2), written.heading(NESTED, 5),
            written.words(WEIGHT / 2)
        );
        Files.writeString(this.root.resolve(CHAPTER), nested + "\n");
        String dominant = written.heading(SUBSECTION, 3) + BLANK + "include::%s[]".formatted(CHAPTER);
        assertEquals(
            List.of(written.expected(WEIGHT, MINOR)),
            this.messages(written.parent(written.minor(1, MINOR), written.minor(2, SMALLEST), dominant))
        );
    }

    /*
     * Each group of siblings is judged on its own. The third subsection outweighs its siblings, and
     * inside it the last of its own subsections outweighs the two short ones beside it, so both are
     * reported, in the order the document writes their parents.
     */
    @Test
    void judgesEveryGroupOfSiblingsOnItsOwn() {
        DominantOutline written = this.outline;
        String inner = String.join(
            BLANK, written.heading(SUBSECTION, 3), written.heading(NESTED, 4), written.words(SMALLEST),
            written.heading(NESTED, 5), written.words(SMALLEST), written.heading(NESTED, 6),
            written.heading(DEEPEST, 7), written.words(WEIGHT / 2), written.heading(DEEPEST, 8),
            written.words(WEIGHT / 2)
        );
        String text = written.parent(written.minor(1, MINOR), written.minor(2, SMALLEST), inner);
        assertEquals(
            List.of(written.expected(WEIGHT + 2 * SMALLEST, MINOR), written.expected(WEIGHT, SMALLEST)),
            this.messages(text)
        );
    }

    private List<String> messages(String text) {
        return this.workspace().messages(text, DominantSubsection::new);
    }

    private StructureWorkspace workspace() {
        return new StructureWorkspace(this.root, this.outline.language());
    }
}
