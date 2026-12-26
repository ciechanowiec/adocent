package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Complete ability assertions are required in a quoted item, with unchanged evidence and diagnostics.
 */
class AnyoneCitationTest {

    private static final String SOURCES = """

        [[sources]]
        == Sources

        . [[record,Record]]_Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    @TempDir
    private Path root;

    @ParameterizedTest
    @EnumSource(Language.class)
    void doesNotAssembleAUniversalAbilityFromSeparateQuotedItems(Language language) {
        ParsedDocument parsed = this.parsed(
            language,
            claim(language) + "footnote:proof[<<record>>, row: \"+Anyone can+\"; "
                + "<<record>>, row: \"+open the box.+\".]"
        );
        assertEquals(1, new InferencePrefix().findings(parsed).size());
        assertEquals(1, new Overreach().findings(parsed).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void doesNotAssembleAUniversalAbilityFromSeparateFootnotes(Language language) {
        ParsedDocument parsed = this.parsed(
            language,
            claim(language) + "footnote:first[<<record>>, row: \"+The box can be opened+\".]"
                + "footnote:second[<<record>>, row: \"+by anybody+\".]"
        );
        assertEquals(1, new InferencePrefix().findings(parsed).size());
        assertEquals(1, new Overreach().findings(parsed).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsAnAffirmativeSentenceAfterAQuotedQuestion(Language language) {
        String quote = "Can anybody open the box? Anyone can open the box.";
        ParsedDocument parsed = this.parsed(
            language, claim(language) + "footnote:proof[<<record>>, row: \"+" + quote + "+\".]"
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
        assertTrue(parsed.document().source().text().contains(quote));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void keepsAuthoredCodeOutsideAbilityClaims(Language language) {
        String label = language == Language.ENGLISH ? "The label is" : "Etykieta to";
        ParsedDocument parsed = this.parsed(
            language, label + " `Anyone can open the box.`.footnote:proof[<<record>>, row: \"+A label exists.+\".]"
        );
        assertEquals(List.of(), new InferencePrefix().findings(parsed));
        assertEquals(List.of(), new Overreach().findings(parsed));
    }

    private ParsedDocument parsed(Language language, String body) {
        return new CitationWorkspace(this.root, language).parsed("= Boxes\n\n" + body + SOURCES);
    }

    private static String claim(Language language) {
        return language == Language.ENGLISH ? "Anyone can open the box." : "Każdy może otworzyć pudełko.";
    }
}
