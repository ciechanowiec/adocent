package eu.ciechanowiec.adocent.rule.structure.fragment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A fragment is found at every position the document writes it from outside a quoted block, and
 * the first line the document differs on from a position is named.
 */
@ParameterizedClass
@EnumSource(Language.class)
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

    private final Language language;

    FragmentBlockTest(Language language) {
        this.language = language;
    }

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

    private DocumentSource source(Path root) {
        return new StructureWorkspace(root, this.language).parsed(DOCUMENT).document().source();
    }
}
