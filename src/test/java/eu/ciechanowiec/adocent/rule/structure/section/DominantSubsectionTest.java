package eu.ciechanowiec.adocent.rule.structure.section;

import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.BLANK;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.MINOR;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.SMALLEST;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.SUBSECTION;
import static eu.ciechanowiec.adocent.rule.structure.section.DominantOutline.WEIGHT;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The conditions under which a subsection outweighs its siblings, in English and in Polish.
 *
 * <p>Every scenario is written once and read in both languages, so the two keep the same depth. Each
 * condition is exercised on both sides of its boundary.
 */
@ParameterizedClass
@CsvSource({"ENGLISH, = Guide, path, Topic", "POLISH, = Przewodnik, ścieżka, Temat"})
class DominantSubsectionTest {

    private final DominantOutline outline;

    @TempDir
    private Path root;

    DominantSubsectionTest(Language language, String header, String word, String topic) {
        this.outline = new DominantOutline(language, header, word, topic);
    }

    @Test
    void reportsASubsectionAboveTheRatio() {
        DominantOutline written = this.outline;
        assertEquals(
            List.of(written.expected(WEIGHT, MINOR)),
            this.messages(
                written.parent(written.minor(1, MINOR), written.minor(2, MINOR / 2), written.dominant(WEIGHT))
            )
        );
    }

    /*
     * Twelve hundred words are exactly five times two hundred and forty, which the rule accepts, and
     * more than five times two hundred and thirty-nine, which it reports.
     */
    @ParameterizedTest
    @CsvSource({"240, false", "239, true"})
    void reportsOnlyASubsectionStrictlyAboveTheRatio(int sibling, boolean reported) {
        DominantOutline written = this.outline;
        List<String> expected = reported ? List.of(written.expected(WEIGHT, sibling)) : List.of();
        assertEquals(
            expected,
            this.messages(
                written.parent(written.minor(1, sibling), written.minor(2, SMALLEST), written.dominant(WEIGHT))
            )
        );
    }

    /*
     * Two subsections of unequal size are one comparison rather than an imbalance, however unequal.
     */
    @Test
    void leavesASectionWithTwoSubsectionsUnjudged() {
        DominantOutline written = this.outline;
        assertEquals(List.of(), this.messages(written.parent(written.minor(1, SMALLEST), written.dominant(WEIGHT))));
    }

    /*
     * An outline whose remaining sections are still empty is not judged until two of them hold prose.
     */
    @Test
    void leavesASectionWhoseOtherSubsectionsHoldNoProseUnjudged() {
        DominantOutline written = this.outline;
        assertEquals(
            List.of(), this.messages(written.parent(written.minor(1, 0), written.minor(2, 0), written.dominant(WEIGHT)))
        );
    }

    @Test
    void comparesTheLargestSubsectionWithTheLargestSiblingThatHoldsProse() {
        DominantOutline written = this.outline;
        assertEquals(
            List.of(written.expected(WEIGHT, SMALLEST)),
            this.messages(written.parent(written.minor(1, 0), written.minor(2, SMALLEST), written.dominant(WEIGHT)))
        );
    }

    /*
     * The floor is twice the section body cap of six hundred words.
     */
    @ParameterizedTest
    @CsvSource({"1199, false", "1200, true"})
    void judgesOnlyASubsectionHoldingAtLeastTheFloor(int words, boolean reported) {
        DominantOutline written = this.outline;
        List<String> expected = reported ? List.of(written.expected(words, SMALLEST)) : List.of();
        assertEquals(
            expected,
            this.messages(
                written.parent(written.minor(1, SMALLEST), written.minor(2, SMALLEST), written.dominant(words))
            )
        );
    }

    /*
     * A subsection with nothing nested in it offers no subsections to raise, so its proportions are
     * left to the section body cap.
     */
    @Test
    void leavesALargestSubsectionWithoutSubsectionsOfItsOwnUnjudged() {
        DominantOutline written = this.outline;
        String flat = written.heading(SUBSECTION, 3) + BLANK + written.words(WEIGHT);
        assertEquals(
            List.of(), this.messages(written.parent(written.minor(1, SMALLEST), written.minor(2, SMALLEST), flat))
        );
    }

    @Test
    void readsTheRatioFromTheConfiguration() {
        String settings = """
            rules:
              Structure.DominantSubsection:
                maxRatio: 2
            """;
        DominantOutline written = this.outline;
        int sibling = WEIGHT / 2 - 1;
        String text = written.parent(written.minor(1, sibling), written.minor(2, SMALLEST), written.dominant(WEIGHT));
        assertEquals(List.of(), this.messages(text));
        assertEquals(
            List.of(written.expected(WEIGHT, sibling, 2)),
            this.workspace().messages(settings, text, DominantSubsection::new)
        );
    }

    /*
     * Halving the section body cap halves the floor, so six hundred words become enough to be judged.
     */
    @Test
    void takesTheFloorFromTheSectionBodyCap() {
        String settings = """
            rules:
              Structure.SectionBodyLength:
                maxWords: 300
            """;
        DominantOutline written = this.outline;
        String text = written.parent(
            written.minor(1, SMALLEST), written.minor(2, SMALLEST), written.dominant(WEIGHT / 2)
        );
        assertEquals(List.of(), this.messages(text));
        assertEquals(
            List.of(written.expected(WEIGHT / 2, SMALLEST)),
            this.workspace().messages(settings, text, DominantSubsection::new)
        );
    }

    private List<String> messages(String text) {
        return this.workspace().messages(text, DominantSubsection::new);
    }

    private StructureWorkspace workspace() {
        return new StructureWorkspace(this.root, this.outline.language());
    }
}
