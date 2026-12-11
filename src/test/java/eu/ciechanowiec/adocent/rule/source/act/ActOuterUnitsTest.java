package eu.ciechanowiec.adocent.rule.source.act;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.LegalLocator;
import eu.ciechanowiec.adocent.rule.source.search.SourceLines;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Only explicit archived structure establishes the outer statutory unit of a locator.
 */
class ActOuterUnitsTest {

    private static final String REGULATION = """
        The basis refers to art. 10 of another act.
        § 1. 1. The board acts.
        1) First point.
        2) Second point.
        2. The director acts.
        § 1^1^. The inserted paragraph applies.
        § 2. The board acts.
        § 11. A different paragraph applies.
        """;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "§ 1|The board acts.", "§ 1 ust. 1|The board acts.",
            "§ 1 ust. 1 pkt 2|Second point.", "§ 1 ust. 2|The director acts.",
            "§ 1^1^|The inserted paragraph applies.", "§ 11|A different paragraph applies.",
            "§ 1 i 2|The board acts.", "§ 1-2|The inserted paragraph applies."
        }
    )
    void verifiesParagraphRootsAndTheirSubordinateScopes(String locator, String quote) {
        assertEquals(Optional.empty(), fault(REGULATION, locator, quote));
    }

    @Test
    void namesActualParagraphsWithoutInventingAnArticle() {
        assertEquals(
            Optional.of(
                "The quote is not in § 11 of \"regulation.pdf\", but in § 1 ust. 1 and § 2"
            ), fault(REGULATION, "§ 11", "The board acts.")
        );
        assertTrue(
            fault(REGULATION, "§ 11", "The inserted paragraph applies.").orElseThrow().contains("but in § 1^1^")
        );
        assertTrue(fault(REGULATION, "§ 1^1^", "A different paragraph applies.").orElseThrow().contains("but in § 11"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"§ 1-3", "§ 1 i 2 i 3", "§ 1 oraz 2 lub 3"})
    void verifiesOnlyContiguousSelectedParagraphsAcrossTheirBoundaries(String locator) {
        String source = "§ 1. First.\n§ 2. Second.\n§ 3. Third.";
        assertEquals(Optional.empty(), fault(source, locator, "First. § 2. Second. § 3. Third."));
    }

    @Test
    void preservesListGapsAndRangeEndpointsForParagraphRoots() {
        String source = "§ 1. First.\n§ 2. Second.\n§ 3. Third.";
        assertTrue(fault(source, "§ 1 i 3", "First. § 2. Second. § 3. Third.").isPresent());
        assertTrue(fault(source, "§ 1", "First. § 2. Second.").isPresent());
        assertTrue(fault(source, "§ 3-1", "Third.").orElseThrow().contains("backwards"));
        assertTrue(fault(source, "§ 1-4", "First.").orElseThrow().contains("no reliable heading"));
        assertEquals(
            Optional.empty(), fault(
                "§ 1^1^. First.\n§ 1^2^. Second.\n§ 1^3^. Third.",
                "§ 1^1^-1^3^", "Second."
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"§ 1", "§ 1 ust. 1", "§ 1-2", "§ 1 i 2"})
    void refusesDuplicateOuterParagraphsEvenWhenOnlyOneContainsTheQuote(String locator) {
        String source = "§ 1. 1. Quoted text.\n§ 1. 1. Main text.\n§ 2. End.";
        assertTrue(fault(source, locator, "Main text.").orElseThrow().contains("ambiguous"));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ust. 1.|ust. 1", "pkt 1)|pkt 1", "ppkt a)|ppkt a", "lit. a)|lit. a",
            "tiret pierwsze.|tiret pierwsze", "zd. 1.|zd. pierwsze"
        }
    )
    void verifiesOtherExplicitRootsOnlyWhenNoBroaderStructureContradictsThem(String heading, String locator) {
        assertEquals(Optional.empty(), fault(heading + " The provision applies.", locator, "The provision applies."));
        assertTrue(
            fault("Art. 1. " + heading + " The provision applies.", locator, "The provision applies.")
                .orElseThrow().contains("begin with 'art.'")
        );
    }

    @Test
    void rejectsNestedParagraphsAsRootsInAnArticleBasedAct() {
        String source = "Art. 1. § 1. First.\n§ 2. Second.";
        assertTrue(fault(source, "§ 1", "First.").orElseThrow().contains("begin with 'art.'"));
        assertTrue(fault(source, "§ 1-2", "Second.").orElseThrow().contains("begin with 'art.'"));
        assertEquals(Optional.empty(), fault(source, "art. 1 § 1", "First."));
        assertTrue(fault(REGULATION, "ust. 1 pkt 2", "Second point.").orElseThrow().contains("begin with '§'"));
        assertTrue(fault(REGULATION, "art. 1", "The board acts.").orElseThrow().contains("begin with '§'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"§ 1", "art. 5", "§ 2"})
    void refusesMixedStructureContainingAnEmbeddedArticleHeading(String locator) {
        String source = "§ 1. The amendment reads:\nArt. 5. Quoted wording.\n§ 2. The regulation continues.";
        assertTrue(fault(source, locator, "Quoted wording.").orElseThrow().contains("unambiguous explicit outer"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "1. An unlabelled paragraph.\npkt 1) The provision applies.",
            "Art. 1.. Unresolved enclosing heading.\n§ 1. The provision applies.",
            "§1. Unresolved enclosing heading.\nust. 1. The provision applies.",
            "1. The provision applies.", "1) The provision applies.", "a) The provision applies.",
            "- The provision applies.", "The provision applies."
        }
    )
    void refusesToInferAnOuterUnitFromBareOrIncompleteStructure(String source) {
        assertTrue(
            fault(source, "pkt 1", "The provision applies.").orElseThrow().contains("unambiguous explicit outer")
        );
    }

    @Test
    void keepsWrappedReferencesAndPageContinuationsInsideTheParagraph() {
        String source = "§ 1. This follows\nart. 1 and\n§ 2 of another act.\fThe same paragraph continues.\n§ 2. Next.";
        assertEquals(Optional.empty(), fault(source, "§ 1", "The same paragraph continues."));
        assertTrue(fault(source, "§ 2", "The same paragraph continues.").orElseThrow().contains("but in § 1"));
    }

    @Test
    void neverStartsAnOuterScopeWithABareMarkerAfterItsKindWasEstablished() {
        String source = "ust. 1. First.\n2. Unlabelled second.\nust. 3. Third.";
        assertTrue(fault(source, "ust. 1", "Unlabelled second.").isPresent());
        assertTrue(fault(source, "ust. 2", "Unlabelled second.").isPresent());
        assertEquals(Optional.empty(), fault(source, "ust. 3", "Third."));
    }

    private static Optional<String> fault(String source, String locator, String quote) {
        return ActUnits.of(source).fault(
            LegalLocator.read(locator).orElseThrow(),
            SourceLines.of(quote).collapsed(), locator, "regulation.pdf"
        ).map(worded -> worded.in(Language.ENGLISH));
    }
}
