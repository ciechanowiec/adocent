package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.LanguageText;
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
 * How the uses of a name defined at an anchor keep the form of their definition, in English and
 * Polish.
 *
 * <p>The reading room defines two names that share a word: the capitalized Catalog, and the old
 * catalog in lowercase. A word inside one defined name is never compared with the other, while a
 * use that writes a defined name in another case than its definition is reported. Each language has
 * the same scenarios.
 */
class DefinedNameFormTest {

    private static final TermForm RULE = new TermForm(new Vocabulary(Set.of()));

    /*
     * The reading room's header from the report, and the same header in Polish.
     */
    private static final Path ROOMS = Path.of("src/test/resources/reading-room");

    /*
     * The line every reading-room case adds after the header.
     */
    private static final int CASE_LINE = 14;

    @TempDir
    private Path root;

    static Stream<Arguments> readingRoom() {
        return Stream.of(
            Arguments.of(Language.ENGLISH, ". When a record is open, the Catalog keeps the bookmark.", List.of()),
            Arguments.of(
                Language.ENGLISH, ". When a record is open, the catalog keeps the bookmark.", List.of("catalog")
            ),
            Arguments.of(Language.ENGLISH, ". The Old Catalog keeps no history.", List.of("Old Catalog")),
            Arguments.of(
                Language.POLISH, ". Gdy rekord jest otwarty, Katalog zbiorów zachowuje zakładkę.", List.of()
            ),
            Arguments.of(
                Language.POLISH, ". Gdy rekord jest otwarty, katalog zbiorów zachowuje zakładkę.", List.of("katalog")
            ),
            Arguments.of(Language.POLISH, ". Stary Katalog nie przechowuje historii.", List.of("Stary Katalog"))
        );
    }

    static Stream<Arguments> reported() {
        return Stream.of(
            Arguments.of(
                Language.ENGLISH,
                "The [[approved-budget]]_Approved Budget_ is the limit set by the board."
                    + " Teams compare spending with the approved budget.",
                List.of("approved budget")
            ),
            Arguments.of(
                Language.ENGLISH,
                "[[approved-budget]]_Approved budget_ is the limit set by the board."
                    + " Teams compare spending with the approved budget. The Approved budget is final.",
                List.of("Approved budget")
            ),
            Arguments.of(
                Language.ENGLISH,
                "The [[catalog]]_Catalog_ is the search service of the library. Readers browse the catalogs daily.",
                List.of("catalogs")
            ),
            Arguments.of(
                Language.POLISH,
                "W tej bibliotece [[budzet]]_Budżet Zatwierdzony_ to limit ustalony przez zarząd."
                    + " Zespoły porównują wydatki z budżetem zatwierdzonym.",
                List.of("budżetem zatwierdzonym")
            ),
            Arguments.of(
                Language.POLISH,
                "[[klient]]_Klient_ to osoba kupująca towar."
                    + " Sklep obsługuje każdego klienta. Zwrot przysługuje Klientowi.",
                List.of("Klientowi")
            ),
            Arguments.of(
                Language.POLISH,
                "W tej bibliotece [[katalog]]_Katalog_ to usługa wyszukiwania."
                    + " Czytelnicy przeglądają katalogi codziennie.",
                List.of("katalogi")
            )
        );
    }

    /*
     * An inflection or a possessive of the defined form, a mention in italics, a heading, a hyphenated
     * compound, and a definition opening its sentence whose uses keep its capital.
     */
    static Stream<Arguments> englishAccepted() {
        return Stream.of(
            Arguments.of(
                Language.ENGLISH,
                "The [[catalog]]_Catalog_ is the search service of the library."
                    + " The Catalog's bookmark stays. Readers browse the Catalogs daily."
            ),
            Arguments.of(
                Language.ENGLISH,
                "The [[catalog]]_Catalog_ is the search service of the library."
                    + " The word _catalog_ names no other one."
            ),
            Arguments.of(
                Language.ENGLISH,
                """
                    The [[catalog]]_Catalog_ is the search service of the library.

                    == Searching the catalog

                    Readers search."""
            ),
            Arguments.of(
                Language.ENGLISH,
                "The [[catalog]]_Catalog_ is the search service of the library."
                    + " A catalog-based index is faster."
            ),
            Arguments.of(
                Language.ENGLISH,
                "[[approved-budget]]_Approved budget_ is the limit set by the board."
                    + " Teams compare spending with the Approved budget."
            )
        );
    }

    static Stream<Arguments> polishAccepted() {
        return Stream.of(
            Arguments.of(
                Language.POLISH,
                "W tej bibliotece [[katalog]]_Katalog_ to usługa wyszukiwania."
                    + " Zakładka Katalogu zostaje. Czytelnicy przeglądają Katalogi codziennie."
            ),
            Arguments.of(
                Language.POLISH,
                "W tej bibliotece [[katalog]]_Katalog_ to usługa wyszukiwania."
                    + " Słowo _katalog_ nie nazywa innej usługi."
            ),
            Arguments.of(
                Language.POLISH,
                """
                    W tej bibliotece [[katalog]]_Katalog_ to usługa wyszukiwania.

                    == Przeszukiwanie katalogu

                    Czytelnicy szukają."""
            ),
            Arguments.of(
                Language.POLISH,
                "W tej bibliotece [[katalog]]_Katalog_ to usługa wyszukiwania."
                    + " Indeks katalog-kartoteka działa szybciej."
            ),
            Arguments.of(
                Language.POLISH, "[[klient]]_Klient_ to osoba kupująca towar. Sklep obsługuje każdego Klienta."
            )
        );
    }

    @ParameterizedTest
    @MethodSource("readingRoom")
    @SneakyThrows
    void comparesAWordOnlyWithTheUsesOfItsOwnDefinedName(Language language, String line, List<String> reported) {
        String room = Files.readString(ROOMS.resolve("header." + language.label() + ".adoc"));
        List<Finding> onLine = this.findings(language, room + line + "\n").stream()
            .filter(finding -> finding.span().startLine() == CASE_LINE)
            .toList();
        assertEquals(reported, ReportedForms.of(onLine), line);
    }

    @ParameterizedTest
    @MethodSource("reported")
    void reportsAUseWrittenInAnotherCaseThanItsDefinition(Language language, String body, List<String> reported) {
        assertEquals(reported, ReportedForms.of(new LanguageText(this.root, language).checked(RULE, body)), body);
    }

    @ParameterizedTest
    @MethodSource({"englishAccepted", "polishAccepted"})
    void acceptsTheFormsADefinitionAndItsPositionAllow(Language language, String body) {
        assertEquals(List.of(), new LanguageText(this.root, language).checked(RULE, body), body);
    }

    @SneakyThrows
    private List<Finding> findings(Language language, String document) {
        Path input = this.root.resolve(language == Language.ENGLISH ? "room.adoc" : "czytelnia.pl.adoc");
        Files.writeString(input, document);
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(input), language).parsed();
        return RULE.findings(parsed);
    }
}
