package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.vocabulary.VocabularyAssembly;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class DefinitionUseTest {

    private static final Vocabulary EMPTY = new Vocabulary(Set.of());

    private static final String DEFINITIONS = """
        A project's [[budget]]_Approved Budget_ is the spending limit authorized by its board.

        A [[deposit]]_rental deposit_ is a sum held as security for the tenant's obligations.
        """;

    private static final String POLISH = """
        [[limit-dnia]]_Limit Dnia_ to kwota przyjęta przez radę.

        [[kaucja]]_kaucja_ jest kwotą wpłacaną jako zabezpieczenie.

        """;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The team checks the xref:#budget[Approved Budget].",
            "The team checks the xref:budget[Approved Budget].",
            "See xref:#budget[the defined term Approved Budget].",
            "The team checks xref:#budget[the board's spending limit].",
            "The xref:#budget[board's spending limit] applies. The defined term Approved "
                + "Budget names the cap.",
            "The team checks an approved budget from another project.",
            "The defined term xref:#budget[Approved Budget] names the cap. Approved Budget "
                + "appears in the report.",
            "The field `approved_budget` stores the limit.",
            "The team writes `xref:#budget[approved budget]` as an example.",
            "The team writes `the defined term Approved Budget` as an example.",
            "____\nThe defined term Approved Budget names the cap.\n____",
            "----\nThe defined term Approved Budget names the cap.\n----",
            "xref:#deposit[Rental deposit] secures payment.",
            "[[use]]xref:#deposit[Rental deposit] secures payment.",
            "The tenant signs. xref:#deposit[Rental deposit] secures payment."
        }
    )
    void preservesEstablishedNamesParaphrasesOrdinarySensesAndProtectedText(String use, @TempDir Path root) {
        assertEquals(
            List.of(), new DefinitionUse(EMPTY).findings(parsed(root, DEFINITIONS + "\n" + use, Language.ENGLISH))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The team checks the xref:#budget[approved budget].",
            "The team checks the xref:document.adoc#budget[approved budget].",
            "The team checks the xref:#budget[\"approved budget\",role=jump].",
            "The team checks the xref:#budget[approved\nbudget].",
            "The tenant pays a xref:#deposit[Rental deposit].",
            "The tenant pays [[use]]a xref:#deposit[Rental deposit].",
            "`Cash` xref:#deposit[Rental deposit] secures payment."
        }
    )
    void comparesTheNameToItsExplicitTarget(String use, @TempDir Path root) {
        ParsedDocument document = parsed(root, DEFINITIONS + "\n" + use, Language.ENGLISH);
        assertEquals(1, new DefinitionUse(EMPTY).findings(document).size());
        assertTrue(new DefinitionUse(EMPTY).findings(document).getFirst().message().contains("capitalization"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The defined term Approved Budget names the cap.",
            """
                The xref:#budget[board's spending limit] applies.

                The defined term Approved \
                Budget names the cap.""",
            "The defined term Approved Budget names the cap. The defined term "
                + "xref:#budget[Approved Budget] occurs later.",
            "The defined term xref:#deposit[Approved Budget] names the cap.",
            "The defined term xref:#budget[Approved Budget] names the cap. The defined term "
                + "xref:#deposit[Approved Budget] occurs later."
        }
    )
    void requiresTheFirstExplicitNameToLinkItsDefinition(String use, @TempDir Path root) {
        ParsedDocument document = parsed(root, DEFINITIONS + "\n" + use, Language.ENGLISH);
        assertEquals(1, new DefinitionUse(EMPTY).findings(document).size());
        assertTrue(new DefinitionUse(EMPTY).findings(document).getFirst().message().contains("definition"));
    }

    @Test
    void doesNotInventANameFromADescriptiveWrongLookingLink(@TempDir Path root) {
        assertEquals(
            List.of(), new DefinitionUse(EMPTY).findings(
                parsed(root, DEFINITIONS + "\nSee xref:#deposit[Approved Budget].", Language.ENGLISH)
            )
        );
    }

    @Test
    void preservesAnEarlyExplanationAndTheDefiningParagraph(@TempDir Path root) {
        assertEquals(
            List.of(), new DefinitionUse(EMPTY).findings(
                parsed(
                    root,
                    "The xref:#budget[Approved Budget] caps spending.\n\n" + DEFINITIONS
                        + "The defined term rental deposit names the security.\n", Language.ENGLISH
                )
            )
        );
    }

    @Test
    void doesNotReadMereAnchoredEmphasisAsADefinition(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, "The [[task]]_Task_ is late.\n\nUse xref:#task[task].", Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionInventory(document, EMPTY).terms());
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(document));
    }

    @Test
    void preservesAmbiguousDeclarations(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, DEFINITIONS + "\nA [[second]]_Approved Budget_ is a different limit.\n\n"
                + "The defined term Approved Budget names the cap.", Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(document));
    }

    @Test
    void preservesADuplicateTarget(@TempDir Path root) {
        ParsedDocument document = parsed(
            root, DEFINITIONS + "\n[[budget]]Another target.\n\n"
                + "The team checks xref:#budget[approved budget].", Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(document));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zespół sprawdza xref:#limit-dnia[Limit Dnia].",
            "Zespół sprawdza xref:#limit-dnia[kwotę rady].",
            "Zdefiniowany termin xref:#limit-dnia[Limit Dnia] oznacza kwotę. Limit Dnia obowiązuje.",
            "xref:#kaucja[Kaucja] stanowi zabezpieczenie."
        }
    )
    void preservesThePolishNominalDefinitions(String use, @TempDir Path root) {
        ParsedDocument document = parsed(root, POLISH + use, Language.POLISH);
        assertEquals(2, new DefinitionInventory(document, EMPTY).terms().size());
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(document));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zespół sprawdza xref:#limit-dnia[limit dnia].",
            "Zdefiniowany termin Limit Dnia oznacza kwotę.",
            "Zdefiniowany termin xref:#kaucja[Limit Dnia] oznacza kwotę."
        }
    )
    void checksExplicitPolishNameUses(String use, @TempDir Path root) {
        assertEquals(1, new DefinitionUse(EMPTY).findings(parsed(root, POLISH + use, Language.POLISH)).size());
    }

    static Stream<Arguments> openingDefinitions() {
        return Stream.of(
            opening(Language.POLISH, "[[zlecenie]]_Zlecenie_ to polecenie sporządzenia dokumentu.", "zlecenie", 0),
            opening(Language.ENGLISH, "[[cache]]_Cache_ is a temporary store.", "cache", 0),
            opening(Language.POLISH, "[[stolica]]_Warszawa_ to miasto stołeczne.", "stolica[warszawa", 1),
            opening(Language.POLISH, "[[quorin]]_Quorin_ to system rozliczeń.", "quorin", 1),
            opening(
                Language.POLISH, "W umowie [[kaucja]]_Kaucja_ jest kwotą wpłacaną jako zabezpieczenie.", "kaucja", 1
            )
        );
    }

    /*
     * A definition opening its sentence capitalizes its name for the sentence, so a later use written
     * in lowercase keeps the name. The capital stays the name's where the dictionary reads the word as
     * a name or not at all, and where the definition stands inside its sentence.
     */
    @ParameterizedTest
    @MethodSource("openingDefinitions")
    void readsTheCapitalOfADefinitionOpeningItsSentenceAsTheSentences(
        Language language, String body, int expected, @TempDir Path root
    ) {
        assertEquals(expected, new DefinitionUse(EMPTY).findings(parsed(root, body, language)).size(), body);
    }

    @ParameterizedTest
    @CsvSource(
        {
            "Art direction, art direction, 0",
            "Art direction, Art direction, 0",
            "Art history, art history, 0",
            "Art direction, art Direction, 1",
            "Art Direction, art direction, 1",
            "art direction, Art direction, 1",
            "Art, art, 1",
            "London office, london office, 1",
            "London office, London office, 0",
            "English language, english language, 1",
            "Quorin platform, quorin platform, 1",
            "Apple account, Apple account, 0",
            "Apple account, apple account, 0"
        }
    )
    void preservesAmbiguousOpeningCapitalsWithoutRelaxingEstablishedNames(
        String written, String shown, int expected, @TempDir Path root
    ) {
        String body = "[[term]]_%s_ is a description of the concept.\n\nRead xref:#term[%s]."
            .formatted(written, shown);
        assertEquals(expected, new DefinitionUse(EMPTY).findings(parsed(root, body, Language.ENGLISH)).size());
    }

    @Test
    void retainsAnAmbiguousCapitalChosenInsideTheDefinitionSentence(@TempDir Path root) {
        String body = "The term [[direction]]_Art direction_ is a description of the visual language.\n\n"
            + "Read xref:#direction[art direction].";
        assertEquals(1, new DefinitionUse(EMPTY).findings(parsed(root, body, Language.ENGLISH)).size());
    }

    @ParameterizedTest
    @SneakyThrows
    @CsvSource({"Art, 1", "[Aa]rt, 0"})
    void letsFixedVocabularySettleAnAmbiguousOpeningCapital(String entry, int expected, @TempDir Path root) {
        Path vocabularyFile = Files.writeString(root.resolve("vocabulary.txt"), entry);
        Vocabulary vocabulary = new VocabularyAssembly(Language.ENGLISH, vocabularyFile).assembled();
        String body = "[[direction]]_Art direction_ is a description of the visual language.\n\n"
            + "Read xref:#direction[art direction].";
        assertEquals(expected, new DefinitionUse(vocabulary).findings(parsed(root, body, Language.ENGLISH)).size());
    }

    @ParameterizedTest
    @SneakyThrows
    @CsvSource(
        {
            "Beacon, Beacon, Beacon",
            "'', Beacon, beacon",
            "[Bb]eacon, Beacon, beacon",
            "beacon, Beacon, beacon",
            "Beacon, Beacon service, Beacon service",
            "[Bb]eacon, Beacon service, beacon service",
            "Beacon service, Beacon service, beacon service"
        }
    )
    void preservesTheOpeningCapitalOnlyWhenVocabularyFixesTheFirstWordAsWritten(
        String entry, String written, String established, @TempDir Path root
    ) {
        Path vocabularyFile = Files.writeString(root.resolve("vocabulary.txt"), entry);
        Vocabulary vocabulary = new VocabularyAssembly(Language.ENGLISH, vocabularyFile).assembled();
        ParsedDocument document = parsed(
            root, "[[beacon]]_%s_ is the administrative app.".formatted(written), Language.ENGLISH
        );
        assertEquals(
            List.of(established),
            new DefinitionInventory(document, vocabulary).terms().stream().map(DefinitionTerm::name).toList()
        );
    }

    /*
     * The use links the definition by its identifier and shows the name in lowercase. An identifier
     * that differs from the name is written as the identifier, an opening bracket and the shown name.
     */
    private static Arguments opening(Language language, String definition, String use, int expected) {
        String link = use.contains("[") ? use + "]" : use + "[" + use + "]";
        return Arguments.of(language, definition + "\n\nSee xref:#" + link + ".", expected);
    }

    @Test
    void recognizesNominalModifiersButNotAPolishProperty(@TempDir Path root) {
        ParsedDocument modified = parsed(
            root,
            "A [[limit]]_Daily Limit_ is a legal limit.\n\nUse xref:#limit[daily limit].", Language.ENGLISH
        );
        assertEquals(1, new DefinitionUse(EMPTY).findings(modified).size());
        ParsedDocument property = parsed(
            root,
            "[[task]]_Zadanie_ jest spóźnione.\n\nSprawdź xref:#task[zadanie].", Language.POLISH
        );
        assertEquals(List.of(), new DefinitionInventory(property, EMPTY).terms());
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(property));
    }

    @Test
    @SneakyThrows
    void doesNotAssignALocalNameToAForeignDefinition(@TempDir Path root) {
        Files.writeString(
            root.resolve("other.adoc"), "= Other\n\nA [[budget]]_Approved Budget_ is a spending limit.\n"
        );
        ParsedDocument document = parsed(
            root, DEFINITIONS + "\nThe defined term xref:other.adoc#budget[approved budget] names a foreign cap.",
            Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(document));
    }

    @SneakyThrows
    static ParsedDocument parsed(Path root, String body, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Terms\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
