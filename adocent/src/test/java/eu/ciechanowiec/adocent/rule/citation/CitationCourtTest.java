package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CitationMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A court abbreviation in quoted evidence supports the court's full name in a claim, and nothing else
 * the claim states.
 */
class CitationCourtTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|Uchwała Sądu Najwyższego dotyczy szkód|Uchwała SN dotyczy szkód
            POLISH|Uchwałę Sąd Najwyższy podjął we wrześniu|Uchwała SN z września
            POLISH|Według Sądu Najwyższego uchwała nie definiuje naprawy|SN, w treści uchwały nie zdefiniował naprawy
            POLISH|Uchwała Sądu Najwyższego dotyczy szkód|Uchwała Sądu Najwyższego dotyczy szkód
            POLISH|SN podjął uchwałę|Sąd Najwyższy podjął uchwałę
            POLISH|Naczelny Sąd Administracyjny oddalił skargę|NSA oddalił skargę
            ENGLISH|The Supreme Court adopted the resolution|Uchwała SN z września
            ENGLISH|The Court of Justice of the European Union ruled|The CJEU ruled
            ENGLISH|The CJEU ruled on the claim|The Court of Justice of the European Union ruled
            ENGLISH|The Court of Justice ruled on the claim|The CJEU ruled on the claim
            """
    )
    void acceptsACourtNameTheQuoteWritesByItsAbbreviation(Language language, String claim, String quote) {
        ParsedDocument parsed = this.cited(language, claim, quote);
        assertEquals(List.of(), new InferencePrefix().findings(parsed), claim + " / " + quote);
        assertEquals(List.of(), new Overreach().findings(parsed), claim + " / " + quote);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|Uchwała Sądu Najwyższego dotyczy szkód|Uchwała dotyczy szkód|Najwyższego
            POLISH|Sąd Najwyższy podjął uchwałę|sn podjął uchwałę|Najwyższy
            POLISH|Sąd Najwyższy podjął uchwałę|SNA podjęła uchwałę|Najwyższy
            POLISH|Sąd Najwyższy podjął uchwałę|NSA podjął uchwałę|Najwyższy
            POLISH|Sąd Najwyższy rozpoznał tylko kasację|SN rozpoznał kasację|tylko
            POLISH|Sąd Najwyższy rozpoznał każdą kasację|SN rozpoznał kasację|każdą
            ENGLISH|The Court of Justice of the European Union ruled on all claims|The CJEU ruled on the claims|all
            ENGLISH|The Court of Justice of the European Union ruled on its only claim|The CJEU ruled on a claim|only
            ENGLISH|The CJEU ruled on every claim|The Court of Justice ruled on the claim|every
            ENGLISH|The Court of Justice ruled on the highest claim|The CJEU ruled on the claim|highest
            """
    )
    void reportsWhatTheAbbreviationDoesNotSupport(Language language, String claim, String quote, String unsupported) {
        ParsedDocument parsed = this.cited(language, claim, quote);
        String expected = WordingCatalog.carried().formatted(CitationMessage.OVERREACH, language, unsupported);
        assertEquals(List.of(expected), new Overreach().findings(parsed).stream().map(Finding::message).toList());
        assertEquals(1, new InferencePrefix().findings(parsed).size());
    }

    private ParsedDocument cited(Language language, String claim, String quote) {
        return new CitationWorkspace(this.root, language).parsed(
            """
                = Ruling Notes

                %s.footnote:ruling[<<record>>, row: "+%s+".]

                [[sources]]
                == Sources

                . [[record,Ruling Record]]_Ruling Record_
                [horizontal.source-fields]
                Type:: Report
                """.formatted(claim, quote)
        );
    }
}
