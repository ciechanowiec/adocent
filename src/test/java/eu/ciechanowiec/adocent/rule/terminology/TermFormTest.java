package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.PolishText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How one multi-word term written in different forms is recognized in English and Polish.
 *
 * <p>Each rejected document writes one term in a form other than the one it chose first, and the
 * test names every occurrence the rule reports. Each accepted document writes the same words in forms
 * that grammar, the position of a word or markup explains: inflection, plural, a sentence start, a
 * heading, a hyphenated modifier, a code span, a quotation or a longer name.
 */
class TermFormTest {

    private static final TermForm RULE = new TermForm(new Vocabulary(Set.of()));

    private static final String FILLER = "Filler text keeps the paragraphs apart.\n\n";

    private static final int DISTANT = 20;

    private static final char TYPOGRAPHIC_APOSTROPHE = 0x2019;

    @TempDir
    private Path root;

    static Stream<Arguments> english() {
        return Stream.of(
            Arguments.of("The Price List is attached. Customers read the price list online.", List.of("price list")),
            Arguments.of(
                "The full-page cache holds copies. A purge empties the full page cache.", List.of("full page cache")
            ),
            Arguments.of(
                "The full-page cache holds copies. The full page cache is small. The full page cache is fast.",
                List.of("full page cache", "full page cache")
            ),
            Arguments.of(
                "The Error Log is rotated.\n\n|===\n|Name |Days\n\n|Retention |the error log\n|===",
                List.of("error log")
            ),
            Arguments.of("* the Price List for dealers\n* the price list for resellers", List.of("price list")),
            Arguments.of(
                "The Price List is attached.\n\n" + FILLER.repeat(DISTANT) + "Dealers read the price list.",
                List.of("price list")
            ),
            Arguments.of("The Price List is attached. The new price list is shorter.", List.of("price list")),
            Arguments.of(
                "The Supplier Portal stores records. The supplier portal's records persist.",
                List.of("supplier portal's")
            ),
            Arguments.of(
                "The full-page cache's size changes. The full page cache stores data.", List.of("full page cache")
            ),
            Arguments.of("The API Gateway routes calls. The api gateway logs calls.", List.of("api gateway")),
            Arguments.of("Error log entries are kept. The Error Log is rotated.", List.of("Error log")),
            Arguments.of(
                "The Price List is attached. Customers read the price list. The price list changes yearly.",
                List.of("Price List")
            ),
            Arguments.of(
                ". Daily Error Log: The file is kept.\n. Weekly Error Log: The file is renamed.\n\n"
                    + "Operators read the error log.",
                List.of("Error Log", "Error Log")
            ),
            Arguments.of(
                "The error log is rotated. Rotation of the Error Log runs nightly.", List.of("Error Log")
            )
        );
    }

    static Stream<String> englishAccepted() {
        return Stream.of(
            "The Supplier Portal's own address changes yearly. The Supplier Portal address is listed.",
            "The Supplier Portal's address changes yearly. The Supplier Portal address is listed.",
            "The Segment NodeStore stores records."
                + " The document format has no analog of the Segment NodeStore's bulk records.",
            "The Segment NodeStore's records persist. The Segment NodeStore stores records.",
            "The Supplier Portals store records. The Supplier Portals' own records persist.",
            "The Supplier Portal stores records. The Supplier Portal%ss records persist."
                .formatted(TYPOGRAPHIC_APOSTROPHE),
            "The Supplier Portal stores records. The Supplier Portal's own records persist.",
            "The error log is rotated. Error log entries are kept.",
            "== Price Lists\n\nThe price list is attached.",
            "The town designs the new culverts. New culverts carry more water.",
            "== Error Log Retention\n\nThe error log is rotated daily.",
            "The user journey starts at home. User journeys end at checkout. Two user journeys overlap.",
            "The 10 test pages load fast. The test pages are listed.",
            "The `Content-Security-Policy` header lists sources. The content security policy blocks scripts.",
            "See https://example.org/error-log for the error log.",
            "The \"Save Changes\" button stores the save changes list.",
            "The error log is rotated.footnote:[Operations manual, p. 3: \"The Error Log is rotated daily.\"]",
            "The committee's decision stands. The committee decision was published.",
            "Sign the form and re-sign the renewal. Staff resign rarely.",
            "The Test Page loads fast. The page shows prices.",
            "The error log is rotated.\n\n----\nThe Error Log entries\n----",
            "The long-term plan covers staffing. In the long term, staffing grows.",
            "The UCI Request for Proposal is due. The club requests the form.",
            "The home-page load is small. The home page loads and runs a program.",
            "The Request for Proposal is due. The UCI request list is short.",
            "|===\n|Step |Owner\n\n|Restrict the Calendar Files |the team\n|===\n\nThe calendar files are public.",
            ". *Explanation and material risk*\n+\nA Material Risk is a risk the review found.",
            "The approved budget is final.\n\n====\nThe Approved Budget is final.\n====",
            "The link-text rule reads links. The link text names the target.",
            "Request-line and status-line checks run first. The status line ends the head.",
            "The anchor ID is unique. Anchor IDs are listed. The anchor IDs never repeat.",
            "A defined term is written _Approved Budget_, not _approved budget_. The Approved Budget is final.",
            "Follow up with the vendor. The follow-up is due on Monday.",
            "Google Cloud Storage keeps backups. The cloud storage costs little.",
            "See xref:#retention[Error Log Retention] for details. The error log retention is 30 days.",
            "[[retention]]\n== Retention\n\nThe error log is rotated.",
            "|===\n|Error Log |Days\n\n|rotated |30\n|===\n\nThe error log is rotated.",
            "Run it now.",
            "The Error Log is rotated. The Error Log is archived.",
            "The ozone layer thins in spring. Delegates met at the Conference for the Protection of the Ozone Layer."
        );
    }

    static Stream<Arguments> polish() {
        return Stream.of(
            Arguments.of(
                "Strony podpisały umowę ramową w marcu. Umowa Ramowa obowiązuje od stycznia.", List.of("Umowa Ramowa")
            ),
            Arguments.of(
                "Klient przyjął Ofertę Wiążącą. Zespół wysłał Wiążącą Ofertę.", List.of("Wiążącą Ofertę")
            ),
            Arguments.of(
                "Zespół przygotował ofertę wiążącą. Klient odrzucił ofertę wiazaca.", List.of("ofertę wiazaca")
            ),
            Arguments.of(
                "System ma architekturę klient-serwer. Zespół opisał architekturę klient serwer.",
                List.of("architekturę klient serwer")
            ),
            Arguments.of(
                "Portal Dostawcy działa od rana. Użytkownicy portalu dostawcy logują się rano.",
                List.of("Portal Dostawcy")
            ),
            Arguments.of(
                "Zespół otworzył panel SiteGround. Klient zna Panel SiteGroundu.", List.of("Panel SiteGroundu")
            ),
            Arguments.of(
                "Administrator otworzył konsolę Cloudflare'a. Zespół używa Konsoli Cloudflare'a.",
                List.of("Konsoli Cloudflare'a")
            ),
            Arguments.of(
                "Strony podpisały Umowę Ramową. Klient zna umowę ramową. Płatność wynika z umowy ramowej.",
                List.of("Umowę Ramową")
            ),
            Arguments.of(
                ". Dzienny Dziennik Błędów: Plik jest zachowany.\n"
                    + ". Tygodniowy Dziennik Błędów: Plik jest kopiowany.\n\nOperator czyta dziennik błędów.",
                List.of("Dziennik Błędów", "Dziennik Błędów")
            ),
            Arguments.of(
                "Zespół sprawdza dziennik błędów. Rotacja i Dziennik Błędów działają nocą.", List.of("Dziennik Błędów")
            )
        );
    }

    static Stream<String> polishAccepted() {
        return Stream.of(
            "Umowa ramowa obowiązuje. Strony podpisały umowę ramową. Płatność następuje zgodnie z umową ramową.",
            "== Warunki płatności\n\nKlient zna warunki płatności.",
            "Nowa oferta jest gotowa. Klient woli ofertę nową.",
            "Ta oferta jest ważna. Każda oferta ma numer.",
            "Zespół opisał user journey klienta. Każdy user journey ma cel.",
            "Oferta wiążąca jest gotowa. Klient zgadza się z ofertą wiążącą.",
            "Konsola Cloudflare'a działa. Zespół otworzył konsolę Cloudflare'a.",
            "Oto Portal Dostawcy. Kopia Portalu Dostawcy działa.",
            "== Zakończenie najmu\n\nPo zakończeniu najmu najemca oddaje lokal.",
            "Gmina zamówi projekt nowego przepustu. Nowy przepust będzie większy.",
            "Wniosek dotyczy osoby represjonowanej. Decyzję wydaje Urząd do Spraw Kombatantów i Osób Represjonowanych."
        );
    }

    @ParameterizedTest
    @MethodSource("english")
    void reportsEveryOtherFormOfAnEnglishTerm(String body, List<String> reported) {
        assertEquals(reported, reported(RULE.findings(this.parsed(body))), body);
    }

    @ParameterizedTest
    @MethodSource("englishAccepted")
    void acceptsWhatEnglishGrammarAndMarkupExplain(String body) {
        assertEquals(List.of(), RULE.findings(this.parsed(body)), body);
    }

    @ParameterizedTest
    @MethodSource("polish")
    void reportsEveryOtherFormOfAPolishTerm(String body, List<String> reported) {
        assertEquals(reported, reported(new PolishText(this.root).checked(RULE, body)), body);
    }

    @ParameterizedTest
    @MethodSource("polishAccepted")
    void acceptsWhatPolishGrammarAndMarkupExplain(String body) {
        assertEquals(List.of(), new PolishText(this.root).checked(RULE, body), body);
    }

    private static List<String> reported(List<Finding> findings) {
        return findings.stream()
            .map(Finding::message)
            .map(message -> message.substring(1, message.indexOf("' conflicts")))
            .toList();
    }

    @SneakyThrows
    private ParsedDocument parsed(String body) {
        Path input = this.root.resolve("document.adoc");
        Files.writeString(input, "= Terms\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
