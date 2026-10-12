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
 * The two citation footnotes that define nothing, and are read past for that reason.
 *
 * <p>A footnote written with empty brackets is a later citation of one already written, and a
 * footnote written with no identifier at all is a citation nothing can be a later citation of.
 * Neither defines an identifier, so neither can define one twice, and the rule has to let both stand
 * where the form of what they carry is the form it asks for.
 */
@ParameterizedClass
@EnumSource(Language.class)
class FootnoteFormatTest {

    private static final String DOCUMENT = """
        = Storage Notes

        A record lasts 90 days.footnote:retention[<<storage-spec>>, p. 12: "+A record lasts 90 days.+"]

        The same holds later.footnote:retention[]

        An unnamed citation.footnote:[<<storage-spec>>, p. 13: "+A record lasts 90 days.+"]

        [[sources]]
        == Sources

        . [[storage-spec,Storage Specification]]_Storage Specification_
        [horizontal.source-fields]
        Title:: Storage of customer records
        """;

    private final Language language;

    FootnoteFormatTest(Language language) {
        this.language = language;
    }

    @Test
    void objectsToNeitherALaterCitationNorACitationWithoutAnIdentifier(@TempDir Path root) {
        assertEquals(List.of(), new CitationWorkspace(root, this.language).raised(DOCUMENT, new FootnoteFormat()));
    }
}
