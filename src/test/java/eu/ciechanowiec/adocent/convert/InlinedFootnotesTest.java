package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import java.nio.file.Path;
import java.util.List;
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

        [bibliography]
        == Sources

        * [[[one]]] First source.
        * [[[two]]] Second source.
        """;

    private static final int REUSING = 11;

    private static final int DEFINING = 3;

    @Test
    void writesEveryReuseOnOneLineBackOutAsTheFootnoteItRepeats(@TempDir Path root) {
        Document document = parsed(root);
        InlinedFootnotes inlined = InlinedFootnotes.of(new CitationReading(document));
        assertEquals(
            "Epsilon.footnote:[<<one>> Later body.] Zeta.footnote:[<<two>> Second body.]",
            inlined.in(document.source().at(REUSING))
        );
    }

    @Test
    void namesOnlyTheLinesOnWhichTheDocumentReusesACitationFootnote(@TempDir Path root) {
        InlinedFootnotes inlined = InlinedFootnotes.of(new CitationReading(parsed(root)));
        assertEquals(
            List.of(REUSING), inlined.lines().stream().map(SourceLine::number).sorted().toList()
        );
    }

    @Test
    void keepsALineThatReusesNothingAsTheDocumentWroteIt(@TempDir Path root) {
        Document document = parsed(root);
        InlinedFootnotes inlined = InlinedFootnotes.of(new CitationReading(document));
        assertEquals(
            document.source().at(DEFINING).text(), inlined.in(document.source().at(DEFINING))
        );
    }

    private static Document parsed(Path root) {
        ConvertWorkspace workspace = ConvertWorkspace.at(root);
        return workspace.parsed(workspace.written(DOCUMENT));
    }
}
