package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Synthetic workshop documents exercise introductions through native nesting and attached presentations.
 */
class NumberedIntroductionStructureTest {

    private static final NumberedProseIntroduction RULE = new NumberedProseIntroduction(new Vocabulary(Set.of()));

    private static final int HEADER_LINES = 2;

    @ParameterizedTest
    @CsvSource({"ENGLISH, en", "POLISH, pl"})
    void reportsTheNestedFixtureAndAcceptsItsDirectIntroduction(Language language, String suffix, @TempDir Path root) {
        String resource = "/structure/numbered-prose-introduction/" + suffix + ".adoc";
        String source = new CarriedResource(resource).text();
        List<Finding> found = findings(root, source, language);
        assertEquals(1, found.size());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(3, found.getFirst().span().startColumn());
        assertTrue(found.getFirst().replacement().isEmpty());
        String direct = language == Language.ENGLISH ? ". The worker prepares parcels for delivery."
            : ". Pracownik przygotowuje paczki do wysyłki.";
        String introduction = source.lines().skip(HEADER_LINES).findFirst().orElseThrow();
        assertEquals(List.of(), findings(root, source.replace(introduction, direct), language));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', quoteCharacter = '"', value = {
            "ENGLISH|The worker validates parcels, which contain 12 samples.",
            "ENGLISH|The worker validates 12 parcels.",
            "ENGLISH|The xref:#worker[worker] validates a parcel, which carries a `ready` label.",
            "ENGLISH|xref:#workshop[Cedar Workshop] confirms the parcel.",
            "ENGLISH|The xref:#workshop[Cedar Workshop] confirms the parcel.",
            "ENGLISH|<<workshop,Cedar Workshop>> confirms the parcel.",
            "POLISH|Pracownik sprawdza paczki, które zawierają 12 próbek.",
            "POLISH|Pracownik sprawdza 12 paczek.",
            "POLISH|xref:#pracownia[Pracownia Zorpex] zatwierdza paczkę.",
            "POLISH|<<pracownia,Pracownia Zorpex>> zatwierdza paczkę."
        }
    )
    void recognizesAnOpeningMainClauseBeforeComplexContent(Language language, String item, @TempDir Path root) {
        assertEquals(1, findings(root, document(language, item), language).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', quoteCharacter = '"', value = {
            "ENGLISH|The worker who validates parcels.",
            "ENGLISH|The worker records parcels.",
            "ENGLISH|Cedar Workshop confirms the parcel.",
            "ENGLISH|xref:#workshop[Cedar Workshop] records parcels.",
            "ENGLISH|xref:#workshop[cedar workshop] confirms the parcel.",
            "ENGLISH|xref:#workshop[`Cedar Workshop`] confirms the parcel.",
            "ENGLISH|'xref:#workshop[Cedar Workshop]' confirms the parcel.",
            "ENGLISH|From xref:#workshop[Cedar Workshop] confirms the parcel.",
            "ENGLISH|xref:#workshop[Cedar Workshop] which confirms the parcel.",
            "ENGLISH|xref:#workshop[Cedar Workshop] parcel.",
            "ENGLISH|Unrecognized zorp.",
            "POLISH|Pracownik, który sprawdza paczki.",
            "POLISH|xref:#pracownia[pracownia zorpex] zatwierdza paczkę.",
            "POLISH|xref:#pracownia[`Pracownia Zorpex`] zatwierdza paczkę.",
            "POLISH|xref:#pracownia[Pracownia Zorpex] która zatwierdza paczkę."
        }
    )
    void leavesMixedFragmentsAndUnprovenSubjectsUnassessed(Language language, String item, @TempDir Path root) {
        assertEquals(List.of(), findings(root, document(language, item), language));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[source,text]%n----%nparcel: sample%n----",
            "....%nparcel: sample%n....",
            "image::parcel.svg[Parcel]",
            "[cols=\"1,1\",options=\"header\"]%n|===%n|Name |Value%n|parcel |sample%n|==="
        }
    )
    void recognizesEveryDirectPresentationAfterAColon(String block, @TempDir Path root) {
        String source = document(Language.ENGLISH, "The worker confirms parcels:") + "\n+\n" + block.formatted();
        assertEquals(1, findings(root, source, Language.ENGLISH).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "", "\n\n[source,text]\n----\nparcel: sample\n----",
            "\n+\n====\nparcel: sample\n====",
            "\n+\n____\nThe worker confirms parcels.\n____"
        }
    )
    void requiresAnAttachedPresentationForAColonEndedItem(String after, @TempDir Path root) {
        String source = document(Language.ENGLISH, "The worker confirms parcels:") + after;
        assertEquals(List.of(), findings(root, source, Language.ENGLISH));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void readsNoExplanationInTheTitleOfAnAttachedBlock(Language language, @TempDir Path root) {
        String sentence = language == Language.ENGLISH
            ? "The worker confirms parcels." : "Pracownik potwierdza paczki.";
        String label = document(language, language == Language.ENGLISH ? "*Confirmation*" : "*Potwierdzenie*");
        String titled = label + "+\n." + sentence + "\n[source,text]\n----\nparcel: sample\n----\n";
        assertEquals(List.of(), findings(root, titled, language));
        assertEquals(1, findings(root, titled + "+\n" + sentence, language).size());
        assertEquals(1, findings(root, label + "+\n" + sentence, language).size());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void preservesGenuineListsWithTheExtendedWording(Language language, @TempDir Path root) {
        String source = language == Language.ENGLISH ? """
            = Supplies

            The parcel contains the following additional items:

            . paper,
            . string.
            """ : """
            = Materiały

            Paczka zawiera następujące dodatkowe elementy:

            . papier,
            . sznurek.
            """;
        assertEquals(List.of(), findings(root, source, language));
    }

    private static String document(Language language, String item) {
        String opening = language == Language.ENGLISH
            ? "The following requirements apply.\n\n. The worker validates parcels."
            : "Obowiązują następujące wymagania.\n\n. Pracownik sprawdza paczki.";
        return "= Catalogue\n\n" + opening + "\n. " + item + "\n";
    }

    @SneakyThrows
    private static List<Finding> findings(Path root, String source, Language language) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, source);
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        return RULE.findings(parsed);
    }
}
