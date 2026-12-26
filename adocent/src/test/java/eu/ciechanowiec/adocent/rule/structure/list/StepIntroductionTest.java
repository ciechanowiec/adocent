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

/**
 * Synthetic action-and-object introductions, with temporal and protected wording kept independent.
 */
class StepIntroductionTest {

    private static final NumberedProseIntroduction RULE = new NumberedProseIntroduction(new Vocabulary(Set.of()));

    private static final int SECOND_INTRODUCTION_LINE = 13;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|The worker completes packing through the following steps.",
            "ENGLISH|The worker accepts a parcel through the following steps.",
            "ENGLISH|The worker performs a check through the following two additional steps.",
            "ENGLISH|The workers complete packing through the following 2 steps.",
            "ENGLISH|The worker completed packing through the following steps.",
            "ENGLISH|The worker accepted a parcel through the following steps.",
            "ENGLISH|The worker _completes_ packing through the following *steps*.",
            "ENGLISH|The worker completes `packing` through the following steps.",
            "ENGLISH|The worker accepts a xref:#parcel[parcel] through the following steps.",
            "ENGLISH|The worker accepts <<parcel,a parcel>> through the following steps.",
            "ENGLISH|The worker completes packing through the following\\nsteps.",
            "ENGLISH|The editor issues an invitation through the following steps.",
            "ENGLISH|The editor creates an account through the following steps.",
            "ENGLISH|The editor registered a device through the following steps.",
            "ENGLISH|The operator configures a printer through the following steps.",
            "ENGLISH|The operator installs a scanner through the following steps.",
            "ENGLISH|The editor publishes a report through the following steps.",
            "POLISH|Pracownik kończy pakowanie w następujących krokach.",
            "POLISH|Pracownik przyjmuje paczkę w następujących krokach.",
            "POLISH|Pracownik wykonuje kontrolę w następujących dwóch dodatkowych krokach.",
            "POLISH|Pracownicy kończą pakowanie w następujących 2 krokach.",
            "POLISH|Pracownik skończył pakowanie w następujących krokach.",
            "POLISH|Pracownik przyjął paczkę w następujących krokach.",
            "POLISH|Pracownik _kończy_ pakowanie w następujących *krokach*.",
            "POLISH|Pracownik kończy `pakowanie` w następujących krokach.",
            "POLISH|Pracownik przyjmuje xref:#paczka[paczkę] w następujących krokach.",
            "POLISH|Pracownik przyjmuje <<paczka,paczkę>> w następujących krokach.",
            "POLISH|Pracownik kończy pakowanie w następujących\\nkrokach.",
            "POLISH|Redaktor wydaje zaproszenie w następujących krokach.",
            "POLISH|Redaktor tworzy konto w następujących krokach.",
            "POLISH|Redaktor zarejestrował urządzenie w następujących krokach.",
            "POLISH|Operator konfiguruje drukarkę w następujących krokach.",
            "POLISH|Operator instaluje skaner w następujących krokach.",
            "POLISH|Redaktor publikuje raport w następujących krokach."
        }
    )
    void reportsSupportedActionsWithTheirObjects(Language language, String introduction, @TempDir Path root) {
        List<Finding> found = findings(root, language, introduction.replace("\\n", "\n"));
        assertEquals(1, found.size());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        assertTrue(found.getFirst().replacement().isEmpty());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', quoteCharacter = '"', value = {
            "ENGLISH|The worker waits through the following steps.",
            "ENGLISH|The worker completes packing during the following steps.",
            "ENGLISH|The worker completes packing through the following phases.",
            "ENGLISH|The worker completes packing through the following steps tomorrow.",
            "ENGLISH|The worker completes packing and waits through the following steps.",
            "ENGLISH|The worker completes packing that continues through the following steps.",
            "ENGLISH|The worker completes packing, then waits through the following steps.",
            "ENGLISH|The worker completes preparation for a wait through the following steps.",
            "ENGLISH|The worker accepts a parcel for a worker through the following steps.",
            "ENGLISH|The worker `completes` packing through the following steps.",
            "ENGLISH|The worker 'accepts' a parcel through the following steps.",
            "ENGLISH|The worker completes packing through the `following steps`.",
            "ENGLISH|The worker completes through the following steps.",
            "ENGLISH|The worker completes zorp through the following steps.",
            "ENGLISH|The worker holds a parcel through the following steps.",
            "ENGLISH|The worker keeps a record through the following steps.",
            "ENGLISH|The editor issues an invitation through the following phases.",
            "ENGLISH|The editor issues an invitation during the following steps.",
            "ENGLISH|The editor issues an invitation and waits through the following steps.",
            "POLISH|Pracownik czeka w następujących krokach.",
            "POLISH|Pracownik kończy pakowanie podczas następujących kroków.",
            "POLISH|Pracownik kończy pakowanie w następujących fazach.",
            "POLISH|Pracownik kończy pakowanie w następujących krokach jutro.",
            "POLISH|Pracownik kończy pakowanie i czeka w następujących krokach.",
            "POLISH|Pracownik kończy pakowanie które trwa w następujących krokach.",
            "POLISH|Pracownik kończy pakowanie, potem czeka w następujących krokach.",
            "POLISH|Pracownik kończy przygotowania do oczekiwania w następujących krokach.",
            "POLISH|Pracownik przyjmuje paczkę dla pracownika w następujących krokach.",
            "POLISH|Pracownik `kończy` pakowanie w następujących krokach.",
            "POLISH|Pracownik 'przyjmuje' paczkę w następujących krokach.",
            "POLISH|Pracownik kończy pakowanie w `następujących krokach`.",
            "POLISH|Pracownik kończy w następujących krokach.",
            "POLISH|Pracownik kończy zorp w następujących krokach.",
            "POLISH|Pracownik trzyma paczkę w następujących krokach.",
            "POLISH|Pracownik przechowuje rejestr w następujących krokach.",
            "POLISH|Redaktor wydaje zaproszenie w następujących fazach.",
            "POLISH|Redaktor wydaje zaproszenie podczas następujących kroków.",
            "POLISH|Redaktor wydaje zaproszenie i czeka w następujących krokach."
        }
    )
    void preservesTemporalProtectedAndUnprovenConstructions(
        Language language, String introduction, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, language, introduction));
    }

    @ParameterizedTest
    @CsvSource({"ENGLISH, en", "POLISH, pl"})
    void reportsBothNestedFixtureIntroductions(Language language, String suffix, @TempDir Path root) {
        String source = new CarriedResource("/structure/numbered-prose-introduction/objects." + suffix + ".adoc")
            .text();
        List<Finding> found = RULE.findings(parsed(root, language, source));
        assertEquals(
            List.of(3, SECOND_INTRODUCTION_LINE), found.stream().map(finding -> finding.span().startLine()).toList()
        );
        assertEquals(List.of(3, 3), found.stream().map(finding -> finding.span().startColumn()).toList());
        String direct = language == Language.ENGLISH ? ". The worker prepares parcels."
            : ". Pracownik przygotowuje paczki.";
        String repaired = source.replaceAll("(?m)^\\. .*", direct);
        assertEquals(List.of(), RULE.findings(parsed(root, language, repaired)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|The worker completes packing through the following steps.|completes packing",
            "POLISH|Pracownik kończy pakowanie w następujących krokach.|kończy pakowanie"
        }
    )
    void preservesDeclaredPredicateNames(Language language, String introduction, String name, @TempDir Path root) {
        NumberedProseIntroduction named = new NumberedProseIntroduction(new Vocabulary(Set.of(name)));
        assertEquals(List.of(), named.findings(parsed(root, language, document(language, introduction))));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|The worker completes packing through the following steps:\\n\\n. sorting,\\n. wrapping.",
            "POLISH|Pracownik kończy pakowanie w następujących krokach:\\n\\n. sortowanie,\\n. owijanie.",
            "ENGLISH|The worker completes packing through the following steps.\\n\\n. sorting,\\n. wrapping.",
            "POLISH|Pracownik kończy pakowanie w następujących krokach.\\n\\n. sortowanie,\\n. owijanie.",
            "ENGLISH|The worker completes packing through the following steps.\\n\\n. The worker validates parcels.",
            "POLISH|Pracownik kończy pakowanie w następujących krokach.\\n\\n. Pracownik sprawdza paczki."
        }
    )
    void requiresOrderedExplanationsAtEveryBoundary(Language language, String body, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, language, "= Parcels\n\n" + body.replace("\\n", "\n"))));
    }

    private static List<Finding> findings(Path root, Language language, String introduction) {
        return RULE.findings(parsed(root, language, document(language, introduction)));
    }

    private static String document(Language language, String introduction) {
        String items = language == Language.ENGLISH
            ? "\n\n. The worker validates parcels.\n. The scanner verifies labels.\n"
            : "\n\n. Pracownik sprawdza paczki.\n. Skaner odczytuje etykiety.\n";
        return "= Parcels\n\n" + introduction + items;
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, Language language, String source) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, source);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
