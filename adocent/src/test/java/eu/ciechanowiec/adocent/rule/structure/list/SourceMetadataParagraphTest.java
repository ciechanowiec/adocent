package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
            WordingCatalog.carried().formatted(StructureProseMessage.PLAIN_PARAGRAPH, this.language, 2),
            found.getFirst().message()
        );
        ParsedDocument repaired = new StructureWorkspace(root, this.language).parsed(
            BODY.replace("Ordinary prose", ". Ordinary prose")
        );
        assertEquals(List.of(), new NumberedParagraphs().findings(repaired));
    }
}
