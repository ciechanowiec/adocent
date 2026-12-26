package eu.ciechanowiec.adocent.document.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Code retains its boundaries before its embedded URLs and macros are excluded from authored wording.
 */
@ParameterizedClass
@EnumSource(Language.class)
class CodeWordingTest {

    private static final String LITERAL = "`qxqzv-1847`";

    private final Language language;

    CodeWordingTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/code-wording/spans.csv", numLinesToSkip = 1)
    void preservesProseBetweenCodeSpansAndEveryOriginalColumn(String code) {
        String written = this.prose().formatted(code, LITERAL, LITERAL);
        String expected = this.prose().formatted(blank(code), blank(LITERAL), blank(LITERAL));
        AuthorWording wording = wording(written);
        assertEquals(expected, wording.text());
        assertEquals(expected, wording.claimText());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.test/qxqzv", "ftp://example.test/qxqzv", "mailto:qxqzv@example.test"})
    void keepsTheSameBoundaryForUnmarkedAddresses(String address) {
        String written = this.prose().formatted(address, LITERAL, LITERAL);
        String expected = this.prose().formatted(blank(address), blank(LITERAL), blank(LITERAL));
        assertEquals(expected, wording(written).text());
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.test[VISIBLE]", "link:other.adoc[VISIBLE]", "xref:#target[VISIBLE]"})
    void retainsTheVisibleLabelOfAnOrdinaryReferenceBesideCode(String reference) {
        String written = this.prose().formatted(reference, LITERAL, LITERAL);
        String label = " ".repeat(reference.indexOf("VISIBLE")) + "VISIBLE ";
        String expected = this.prose().formatted(label, blank(LITERAL), blank(LITERAL));
        assertEquals(expected, wording(written).text());
    }

    private String prose() {
        return this.language == Language.POLISH
            ? "Program pobiera %s i używa %s. Identyfikator %s wskazuje konto."
            : "The program loads %s and uses %s. Identifier %s selects the account.";
    }

    private static AuthorWording wording(String written) {
        return new AuthorWording(
            new DocumentSource(List.of(new SourceLine(Path.of("sample.adoc"), 1, written)))
        );
    }

    private static String blank(String text) {
        return " ".repeat(text.length());
    }
}
