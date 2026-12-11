package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Native group identities survive includes without borrowing independent nested prose.
 */
@ParameterizedClass
@EnumSource(Language.class)
class NumberingBoundaryTest {

    private static final String ITEMS = ". The clerk collects the forms.\n. The guard locks the door.\n";

    private static final String BLOCK = "\n----\ncontent\n----\n\n";

    private final Language language;

    NumberingBoundaryTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void reportsTheIncludedOpeningAtItsOriginalLocation(@TempDir Path root) {
        Files.writeString(root.resolve("opening.adoc"), "The note describes the gate.\n");
        List<Finding> findings = findings(root, "include::opening.adoc[]\n" + BLOCK + ITEMS);
        assertEquals(List.of("opening.adoc:1:1"), locations(findings));
        assertTrue(
            findings.getFirst().message().contains(this.english("immediately followed", "bezpośrednio poprzedza"))
        );
    }

    @Test
    @SneakyThrows
    void distinguishesRepeatedIncludesByNativeOccurrence(@TempDir Path root) {
        Files.writeString(root.resolve("items.adoc"), ITEMS);
        String include = "include::items.adoc[]\n";
        assertEquals(List.of(), findings(root, include + include));
        List<Finding> findings = findings(root, include + BLOCK + include);
        assertEquals(List.of("items.adoc:1:3"), locations(findings));
        assertTrue(findings.getFirst().message().contains(this.english("separate list", "osobną listę")));
    }

    @Test
    void keepsCitationEndedIntroductionsAdjacent(@TempDir Path root) {
        String opening = "The note describes the gate.footnote:gate[A synthetic note.]\n\n";
        assertEquals(List.of(), findings(root, opening + ITEMS));
        assertEquals(List.of("document.adoc:1:1"), locations(findings(root, opening + BLOCK + ITEMS)));
    }

    @Test
    void keepsGenuineListsOutsideTheNumberedProseSequence(@TempDir Path root) {
        String fragments = ". paper,\n. pens.\n";
        assertEquals(List.of(), findings(root, fragments + BLOCK + ITEMS));
        assertEquals(List.of(), findings(root, ITEMS + BLOCK + fragments));
        assertEquals(
            List.of("document.adoc:1:1"), locations(
                findings(root, "The note describes the gate.\n\n" + fragments + BLOCK + ITEMS)
            )
        );
    }

    @Test
    void ignoresProseOwnedByIndependentNestedBlocks(@TempDir Path root) {
        String nested = "====\n" + ITEMS + BLOCK + ITEMS + "====\n\n"
            + "[cols=\"a\"]\n|===\na|" + ITEMS + BLOCK + ITEMS + "|===\n\n"
            + "[quote]\n____\n" + ITEMS + BLOCK + ITEMS + "____\n\n";
        assertEquals(List.of(), findings(root, nested + ITEMS));
    }

    @Test
    void acceptsAnIntroductionBeforeNumberedHeadersWithChildren(@TempDir Path root) {
        String body = """
            The note describes the gate.

            . *Scope*
            .. The clerk collects the forms.
            .. The guard locks the door.
            . The office keeps the forms.
            """;
        assertEquals(List.of(), findings(root, body));
    }

    private List<Finding> findings(Path root, String body) {
        return new NumberedParagraphs().findings(new StructureWorkspace(root, this.language).parsed(body));
    }

    private static List<String> locations(List<Finding> findings) {
        return findings.stream().map(
            finding -> finding.span().path() + ":" + finding.span().startLine()
                + ":" + finding.span().startColumn()
        ).toList();
    }

    private String english(String english, String polish) {
        return Language.ENGLISH == this.language ? english : polish;
    }
}
