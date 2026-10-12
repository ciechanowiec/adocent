package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The quotes whose plus signs never reach the rendered page.
 *
 * <p>A quote carrying no plus sign at all has none to reach the page, and a quote whose plus signs
 * are written without the quotation marks around them is a passthrough that takes effect, so the
 * page shows the wording and not the marks. Both stand, and neither can be shown by the failing
 * fixture, which is written about the one arrangement where the marks do reach the reader.
 */
@ParameterizedClass
@EnumSource(Language.class)
class UnrenderedQuoteTest {

    private static final String DOCUMENT = """
        = Storage Notes

        A record lasts 90 days.footnote:retention[<<storage-spec>>, p. 12: "A record lasts 90 days."]

        Archived records follow.footnote:archive[<<storage-spec>>, p. 13: +A record lasts 90 days.+]

        [[sources]]
        == Sources

        . [[storage-spec,Storage Specification]]_Storage Specification_
        [horizontal.source-fields]
        Title:: Storage of customer records
        """;

    private final Language language;

    UnrenderedQuoteTest(Language language) {
        this.language = language;
    }

    @Test
    void objectsToNeitherAQuoteWithoutPlusSignsNorOneWhosePassthroughTakesEffect(@TempDir Path root) {
        assertEquals(
            List.of(), new CitationWorkspace(root, this.language).raised(DOCUMENT, new UnrenderedQuote())
        );
    }
}
