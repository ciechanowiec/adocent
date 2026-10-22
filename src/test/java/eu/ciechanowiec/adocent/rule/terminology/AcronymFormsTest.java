package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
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
 * Full names written as link text, with letters from inside a word, before {@code , or} or
 * {@code , czyli}, or after the acronym introduce it, and a hyphenated acronym is introduced whole.
 *
 * <p>An acronym used before its full name, a full name that doesn't spell it, and a part of a
 * hyphenated acronym used alone stay reported in English and Polish alike.
 */
class AcronymFormsTest {

    private static final Acronyms RULE = new Acronyms(new Vocabulary(Set.of()));

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Old sprays held https://example.org/c[chlorofluorocarbons^] (CFCs). The CFCs leaked.",
            "ENGLISH|Doctors may offer electroconvulsive therapy (ECT). The ECT takes minutes.",
            "ENGLISH|Rest helps with chronic fatigue syndrome, or CFS. The CFS fades.",
            "ENGLISH|PIRA (Programme for International Reading Assessment) tests pupils. PIRA runs yearly.",
            "ENGLISH|The Open GI Fund Basic Rate (OGIF-BR) pays. The OGIF-BR benefit ends.",
            "ENGLISH|The ultraviolet (UV) light passes. UV-B light burns.",
            "ENGLISH|The GI-BR benefit ends.",
            "POLISH|Lekarz wykonał https://example.org/e[elektrokardiogram^] (EKG). To EKG trwa minutę.",
            "POLISH|Pomaga terapia interpersonalna (TIP). Ta TIP trwa rok.",
            "POLISH|Porównaj produkt krajowy brutto, czyli PKB. To PKB rośnie.",
            "POLISH|ZUS (Zakład Ubezpieczeń Społecznych) wypłaca świadczenia. ZUS działa.",
            "POLISH|Fundusz pracy osób niepełnosprawnych (FP-ON) wspiera firmy. Ten FP-ON działa.",
            "POLISH|Promieniowanie ultrafioletowe (UV) przenika. UV-B parzy.",
            "POLISH|Ten FP-ON działa."
        }
    )
    void acceptsEachFormAndTheLaterUses(Language language, String prose) {
        assertEquals(List.of(), this.raised(language, prose));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|'CFCs'|2|Old sprays held https://example.org/c[fluorocarbons^] (CFCs). The CFCs leaked.",
            "ENGLISH|ECT|1|The ECT takes minutes. Doctors may offer electroconvulsive therapy (ECT).",
            "ENGLISH|UUID|2|Each record has a unique identifier (UUID). Store the UUID.",
            "ENGLISH|CFS|2|Rest helps with chronic fatigue syndrome or CFS. The CFS fades.",
            "ENGLISH|PIRA|2|PIRA (see the appendix) tests pupils. PIRA runs yearly.",
            "ENGLISH|OGIF|1|The OGIF-BR benefit ends.",
            "ENGLISH|OGIF|1|The Open GI Fund Basic Rate (OGIF-BR) pays. The OGIF benefit ends.",
            "POLISH|EKG|2|Lekarz wykonał https://example.org/e[kardiogram^] (EKG). To EKG trwa minutę.",
            "POLISH|TIP|1|Ta TIP trwa rok. Pomaga terapia interpersonalna (TIP).",
            "POLISH|UUID|2|Każdy rekord ma unikalny identyfikator (UUID). Zapisz UUID.",
            "POLISH|PKB|2|Porównaj produkt krajowy brutto czyli PKB. To PKB rośnie.",
            "POLISH|ZUS|2|ZUS (zobacz niżej) wypłaca świadczenia. ZUS działa.",
            "POLISH|FPO|1|Ten FPO-N działa.",
            "POLISH|FPO|1|Fundusz pracy osób niepełnosprawnych (FPO-N) wspiera firmy. Ten FPO działa."
        }
    )
    void reportsUsesBeforeOrWithoutAMatchingFullName(
        Language language, String acronym, int uses, String prose
    ) {
        List<Finding> raised = this.raised(language, prose);
        assertEquals(uses, raised.size());
        assertEquals(
            List.of("'%s' is used before the document expands it".formatted(acronym)),
            raised.stream().map(Finding::message).distinct().toList()
        );
    }

    @SneakyThrows
    private List<Finding> raised(Language language, String prose) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }
}
