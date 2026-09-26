package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A fragment is found at every position the document writes it from outside a quoted block, and
 * the first line the document differs on from a position is named.
 */
class FragmentBlockTest {

    private static final List<String> FRAGMENT = List.of("alpha", "beta");

    private static final String DOCUMENT = """
        = Title

        alpha
        beta

        ----
        alpha
        beta
        ----

        alpha
        beta
        """;

    @Test
    void findsEveryPositionTheFragmentIsWrittenFromOutsideAQuotedBlock(@TempDir Path root) {
        assertEquals(List.of(2, 10), new FragmentBlock(source(root), FRAGMENT).occurrences());
    }

    @Test
    void namesTheFirstLineOfTheFragmentTheDocumentDiffersOn(@TempDir Path root) {
        FragmentBlock block = new FragmentBlock(source(root), List.of("alpha", "gamma"));
        assertEquals(OptionalInt.of(1), block.difference(2));
        assertEquals(OptionalInt.of(0), block.difference(3));
    }

    @Test
    void quotesTheLinesOfAListingWithItsDelimiters(@TempDir Path root) {
        assertEquals(Set.of(5, 6, 7, 8), new FragmentBlock(source(root), FRAGMENT).quoted());
    }

    private static DocumentSource source(Path root) {
        return new StructureWorkspace(root).parsed(DOCUMENT).document().source();
    }
}
