package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

/**
 * One claim language and one quotation language, cited from a single report.
 *
 * <p>A scenario writes its English and Polish wording side by side. The pair picks the wording of
 * each side, so the same scenario covers every combination of claim and quotation language.
 *
 * @param root          the directory the document is written into
 * @param title         the document title
 * @param claimLanguage the language of the document and its claim
 * @param quoteLanguage the language of the quoted evidence
 */
record CitationPair(Path root, String title, Language claimLanguage, Language quoteLanguage) {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    /**
     * Asserts that a claim is supported by the same wording quoted verbatim.
     *
     * @param english the English wording
     * @param polish  the Polish wording
     */
    void assertSupported(String english, String polish) {
        String claim = text(this.claimLanguage(), english, polish);
        String quote = text(this.quoteLanguage(), english, polish);
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed), claim + " / " + quote);
        assertEquals(List.of(), new Overreach().findings(parsed), claim + " / " + quote);
        assertTrue(parsed.document().source().text().contains("\"+" + quote + "+\""));
    }

    /**
     * Asserts that a claim is reported by both citation rules against a quotation that does not support it.
     *
     * @param englishClaim the English claim
     * @param polishClaim  the Polish claim
     * @param englishQuote the English quotation
     * @param polishQuote  the Polish quotation
     */
    void assertUnsupported(String englishClaim, String polishClaim, String englishQuote, String polishQuote) {
        String claim = text(this.claimLanguage(), englishClaim, polishClaim);
        String quote = text(this.quoteLanguage(), englishQuote, polishQuote);
        ParsedDocument parsed = this.cited(claim, quote);
        assertEquals(1, new InferencePrefix().findings(parsed).size(), claim + " / " + quote);
        assertEquals(1, new Overreach().findings(parsed).size(), claim + " / " + quote);
    }

    /**
     * Parses a claim cited with one quotation from the report.
     *
     * @param claim the claim
     * @param quote the verbatim quotation
     * @return the parsed document
     */
    ParsedDocument cited(String claim, String quote) {
        return this.parsed(claim + "footnote:proof[<<record>>, row: \"+" + quote + "+\".]\n");
    }

    /**
     * Parses a document body followed by the report it cites.
     *
     * @param body the document body below the title
     * @return the parsed document
     */
    ParsedDocument parsed(String body) {
        return new CitationWorkspace(this.root(), this.claimLanguage()).parsed(
            "= " + this.title() + "\n\n" + body + SOURCES
        );
    }

    /**
     * Picks the wording written in one language.
     *
     * @param language the language to pick
     * @param english  the English wording
     * @param polish   the Polish wording
     * @return the wording in the language
     */
    static String text(Language language, String english, String polish) {
        return language == Language.ENGLISH ? english : polish;
    }

    /**
     * Lists every claim and quotation language pair.
     *
     * @return the four pairs of English and Polish
     */
    static Stream<Arguments> languages() {
        return Stream.of(
            Arguments.of(Language.ENGLISH, Language.ENGLISH), Arguments.of(Language.ENGLISH, Language.POLISH),
            Arguments.of(Language.POLISH, Language.ENGLISH), Arguments.of(Language.POLISH, Language.POLISH)
        );
    }
}
