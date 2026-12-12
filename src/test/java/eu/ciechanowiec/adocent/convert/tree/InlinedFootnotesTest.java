package eu.ciechanowiec.adocent.convert.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The rewriting the DOCX route makes of every line on which a document reuses a citation footnote.
 *
 * <p>The DocBook route drops the mark a reuse renders as, so a reuse is written back out as an
 * anonymous footnote carrying a copy of the body it repeats. The document read here reuses two
 * footnotes on one line, so the rewriting is read where a replacement shifts the columns of the
 * reuse standing after it.
 *
 * <p>The document also writes an anonymous citation and defines one identifier twice, which are the
 * two shapes the bodies are gathered from a document under.
 */
class InlinedFootnotesTest {

    private static final String DOCUMENT = """
        = Title

        Alpha.footnote:[<<one>> Anonymous body.]

        Beta.footnote:one[<<one>> Earlier body.]

        Gamma.footnote:one[<<one>> Later body.]

        Delta.footnote:two[<<two>> Second body.]

        Epsilon.footnote:one[] Zeta.footnote:two[]

        [[sources]]
        == Sources

        . [[one,First source]]_First source._
        [horizontal.source-fields]
        Type:: Other

        . [[two,Second source]]_Second source._
        [horizontal.source-fields]
        Type:: Other
        """;

    @Test
    void keepsTheLastPreparedDefinitionForEachKnownReuse(@TempDir Path root) {
        ParsedDocument document = parsed(root);
        InlinedFootnotes inlined = inlined(document);
        assertEquals("footnote:[<<one>> Later body.]", inlined.at("one", "").orElseThrow());
        assertEquals("footnote:[<<two>> Second body.]", inlined.at("two", "").orElseThrow());
    }

    @Test
    void keepsDefinitionsAndUnknownReusesOutsideExpansion(@TempDir Path root) {
        InlinedFootnotes inlined = inlined(parsed(root));
        assertEquals(List.of(), inlined.at("one", "A definition.").stream().toList());
        assertEquals(List.of(), inlined.at("unknown", "").stream().toList());
    }

    private static InlinedFootnotes inlined(ParsedDocument document) {
        Map<CitedFootnote, String> bodies = new CitationReading(document).citations().stream()
            .collect(Collectors.toUnmodifiableMap(footnote -> footnote, CitedFootnote::body));
        return InlinedFootnotes.of(bodies);
    }

    private static ParsedDocument parsed(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        return workspace.parsed(workspace.written(DOCUMENT));
    }
}
