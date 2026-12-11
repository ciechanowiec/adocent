package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A filing to a court or an authority has its own source type, a contract template states no parties,
 * and the Polish final standing is written as {@code końcowy}.
 */
class FilingFieldsTest {

    private static final String ENGLISH_FILING = """
        Type:: Filing
        Kind:: complaint to the regional administrative court
        Author:: Commissioner for Human Rights
        Addressee:: Regional Administrative Court in Gdańsk
        Date:: 8 June 2018
        """;

    private static final String POLISH_FILING = """
        Typ:: Pismo procesowe
        Rodzaj:: skarga do wojewódzkiego sądu administracyjnego
        Autor:: Rzecznik Praw Obywatelskich
        Adresat:: Wojewódzki Sąd Administracyjny w Gdańsku
        Data:: 8 czerwca 2018 r.
        """;

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsAFilingWithItsRequiredAndOptionalFields(Language language, @TempDir Path root) {
        String filing = filing(language);
        assertEquals(List.of(), findings(root, language, filing));
        String optional = language == Language.POLISH
            ? "Sygnatura:: V.565.75.2017.GH\nStrony:: Rzecznik Praw Obywatelskich i Rada Miasta Gdańska\n"
            : "Case number:: V.565.75.2017.GH\nParties:: Commissioner for Human Rights and Gdańsk City Council\n";
        assertEquals(List.of(), findings(root, language, filing + optional));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void namesTheMissingAddresseeOfAFiling(Language language, @TempDir Path root) {
        String addressee = language == Language.POLISH ? "Adresat" : "Addressee";
        String filing = filing(language).lines().filter(line -> !line.startsWith(addressee))
            .map(line -> line + "\n").reduce("", String::concat);
        List<Finding> found = findings(root, language, filing);
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains(addressee), found.getFirst().message());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void refusesTheIssuingBodyOfAnAuthorityPositionOnAFiling(Language language, @TempDir Path root) {
        String issuer = language == Language.POLISH ? "Organ wydający:: Rzecznik Praw Obywatelskich\n"
            : "Issuing body:: Commissioner for Human Rights\n";
        assertEquals(1, findings(root, language, filing(language) + issuer).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsAContractTemplateThatStatesNoParties(Language language, @TempDir Path root) {
        String template = language == Language.POLISH
            ? "Typ:: Umowa\nPrawo właściwe:: prawo polskie\nStatus:: roboczy, wzór bez danych stron\n"
            : "Type:: Contract\nGoverning law:: Polish law\nStatus:: draft, template without the parties\n";
        assertEquals(List.of(), findings(root, language, template));
        String parties = language == Language.POLISH ? "Typ:: Umowa\nStrony:: ABC S.A. i XYZ S.A.\n"
            : "Type:: Contract\nParties:: ABC S.A. and XYZ S.A.\n";
        assertEquals(List.of(), findings(root, language, template.replaceFirst("^[^\n]+\n", parties)));
    }

    @Test
    void writesThePolishFinalStandingAsKoncowy(@TempDir Path root) {
        String contract = "Typ:: Umowa\nStrony:: ABC S.A. i XYZ S.A.\nStatus:: %s, zawarto 30 lipca 2026 r.\n";
        assertEquals(List.of(), findings(root, Language.POLISH, contract.formatted("końcowy")));
        List<Finding> found = findings(root, Language.POLISH, contract.formatted("ostateczny"));
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("końcowy"), found.getFirst().message());
    }

    private static String filing(Language language) {
        return language == Language.POLISH ? POLISH_FILING : ENGLISH_FILING;
    }

    private static List<Finding> findings(Path root, Language language, String fields) {
        String opening = language == Language.POLISH
            ? """
                = Dokument

                [[sources]]
                == Źródła

                . [[record,Źródło]]_Źródło_
                [horizontal.source-fields]
                Tytuł:: Źródło
                """
            : """
                = Document

                [[sources]]
                == Sources

                . [[record,Source]]_Source_
                [horizontal.source-fields]
                Title:: Source
                """;
        String ending = language == Language.POLISH
            ? "Nie zarchiwizowano:: egzemplarz papierowy\n" : "Not archived:: paper copy\n";
        SourceReading reading = new SourceWorkspace(root, language).reading(opening + fields + ending);
        return Stream.of(new TypeSchema(reading.repository()), new FieldSchema(reading.repository()))
            .flatMap(check -> check.findings(reading.parsed()).stream()).toList();
    }
}
