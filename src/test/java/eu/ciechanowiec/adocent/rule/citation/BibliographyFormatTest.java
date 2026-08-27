package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the bibliography anchor marks, and what two entries carrying one label render as.
 *
 * <p>The failing fixture of the rule writes a bibliography whose anchor does mark a heading, because
 * a document whose anchor marks nothing has no bibliography for the rest of the fixture to be about.
 * The anchor that marks nothing and the anchor separated from what it marks are therefore written
 * here, and so are the two entries that render as one source under two numbers.
 */
class BibliographyFormatTest {

    @Test
    void objectsToAnAnchorWithNoSectionHeadingUnderIt(@TempDir Path root) {
        assertEquals(
            List.of("The bibliography anchor has no section heading under it"),
            raised(root, "[[sources]]\n")
        );
    }

    @Test
    void objectsToAnAnchorSeparatedFromTheHeadingItMarks(@TempDir Path root) {
        assertEquals(
            List.of("The bibliography anchor is detached from its section heading"),
            raised(
                root,
                """
                    [[sources]]
                    This section lists what the document rests on.

                    == Sources

                    . [[storage-spec,Storage Specification]]_Storage Specification_
                    [horizontal.source-fields]
                    Title:: Storage of customer records
                    """
            )
        );
    }

    @Test
    void objectsToASecondEntryCarryingTheLabelOfTheFirst(@TempDir Path root) {
        assertEquals(
            List.of("The reference label \"Storage Specification\" is already carried by the entry on line 8"),
            raised(
                root,
                """
                    [[sources]]
                    == Sources

                    . [[storage-spec,Storage Specification]]_Storage Specification_
                    [horizontal.source-fields]
                    Title:: Storage of customer records

                    . [[storage-copy,Storage Specification]]_Storage Specification_
                    [horizontal.source-fields]
                    Title:: Storage of customer records held elsewhere
                    """
            )
        );
    }

    private static List<String> raised(Path root, String bibliography) {
        return new CitationWorkspace(root)
            .raised(CitationWorkspace.around(bibliography), new BibliographyFormat());
    }
}
