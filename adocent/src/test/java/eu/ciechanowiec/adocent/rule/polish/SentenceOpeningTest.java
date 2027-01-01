package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A footnote standing before a word hides from a reader whatever its text holds and however long it is.
 */
class SentenceOpeningTest {

    private static final String WORD = "Ustawa";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            footnote:[<text>] Ustawa|true
            footnote:opis[<text> [nawias\\] dalej] Ustawa|true
            Umowa obowiązuje.footnote:[<text>] Ustawa|true
            Umowa footnote:[<text>] Ustawa|false
            footnote:[<text> Ustawa|false
            footnote:[<text> [nawias\\] Ustawa|false
            """
    )
    void readsPastAFootnoteOfAnyLength(String written, boolean opening) {
        assertEquals(opening, opens(written.replace("<text>", "przypis")));
        assertEquals(opening, opens(written.replace("<text>", "przypis ".repeat(12_000).strip())));
    }

    private static boolean opens(String written) {
        DocumentSource source = new DocumentSource(List.of(new SourceLine(Path.of("dokument.pl.adoc"), 1, written)));
        SourceFragment fragment = new SourceFragment(source, 1, 1, 1, written.length());
        return SentenceOpening.at(new LegalReferenceWording(fragment, written), written.indexOf(WORD));
    }
}
