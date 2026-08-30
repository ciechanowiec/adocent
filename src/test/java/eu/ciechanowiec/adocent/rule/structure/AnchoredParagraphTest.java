package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Paragraph numbering where an anchor either stands alone or opens prose on its own line.
 */
class AnchoredParagraphTest {

    private static final String DOCUMENT = """
        = Title

        == Anchored Paragraphs

        [[numbered]]
        . The first paragraph is numbered.

        [[plain]]The second paragraph is plain.
        """;

    @Test
    void distinguishesAnAnchorThatOpensProseFromOneStandingAlone(@TempDir Path root) {
        assertEquals(
            List.of(8),
            new NumberedParagraphs().findings(new StructureWorkspace(root).parsed(DOCUMENT)).stream()
                .map(finding -> finding.span().startLine())
                .toList()
        );
    }
}
