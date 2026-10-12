package eu.ciechanowiec.adocent.rule.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Explicit orphan metadata remains separate from ordinary prose in paragraph-numbering checks.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SourceMetadataParagraphTest {

    private static final String BODY = """
        = Notes

        == Topic

        . The clerk receives materials.

        Ordinary prose remains visible.

        [[sources]]
        == Sources

        . [[first,First]]_First_

        //

        [horizontal.source-fields]
        Title:: First
        Request of:: 21 September 2026
        By:: email

        . [[second,Second]]_Second_
        [horizontal.source-fields]
        Title:: Second
        Request of:: 21 September 2026
        By:: email
        """;

    private final Language language;

    SourceMetadataParagraphTest(Language language) {
        this.language = language;
    }

    @Test
    void keepsOrdinaryProseFindingsWhileExcludingBothDetachedRecords(@TempDir Path root) {
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(BODY);
        List<Finding> found = new NumberedParagraphs().findings(document);
        assertEquals(List.of(7), found.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(Path.of("document.adoc"), found.getFirst().span().path());
        assertEquals(1, found.getFirst().span().startColumn());
        assertEquals(
            "Plain paragraph in a section body of 2 paragraphs, where only one period-ended opening "
                + "paragraph immediately followed by numbered paragraphs may remain plain; "
                + "number a paragraph introducing a standalone block and attach the block with '+'", found.getFirst()
                    .message()
        );
        ParsedDocument repaired = new StructureWorkspace(root, this.language).parsed(
            BODY.replace("Ordinary prose", ". Ordinary prose")
        );
        assertEquals(List.of(), new NumberedParagraphs().findings(repaired));
    }
}
