package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Paragraph numbering where an anchor either stands alone or opens prose on its own line.
 */
@ParameterizedClass
@EnumSource(Language.class)
class AnchoredParagraphTest {

    private static final String DOCUMENT = """
        = Title

        == Anchored Paragraphs

        [[numbered]]
        . The first paragraph is numbered.

        [[plain]]The second paragraph is plain.
        """;

    private final Language language;

    AnchoredParagraphTest(Language language) {
        this.language = language;
    }

    @Test
    void distinguishesAnAnchorThatOpensProseFromOneStandingAlone(@TempDir Path root) {
        assertEquals(
            List.of(8),
            new NumberedParagraphs().findings(new StructureWorkspace(root, this.language).parsed(DOCUMENT)).stream()
                .map(finding -> finding.span().startLine())
                .toList()
        );
    }
}
