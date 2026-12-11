package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Full names written as link text, with letters from inside a word, or with a head word repeated in
 * the parentheses introduce the acronym, and a hyphenated acronym is introduced whole. A full name
 * before {@code , or} or {@code , czyli}, or after the acronym, introduces it in a variant form that
 * receives the established form once, and its later uses need nothing more.
 *
 * <p>An acronym used before its full name, a full name that doesn't spell it, a definition sentence
 * and a part of a hyphenated acronym used alone stay reported in English and Polish alike.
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
            "ENGLISH|The Open GI Fund Basic Rate (OGIF-BR) pays. The OGIF-BR benefit ends.",
            "ENGLISH|The ultraviolet (UV) light passes. UV-B light burns.",
            "ENGLISH|The GI-BR benefit ends.",
            "ENGLISH|The Director of the Fair Trading Office (Director FTO) rules. The Director FTO signs.",
            "ENGLISH|Gross national income (GNI, the total income) rises. GNI grows.",
            "POLISH|Lekarz wykonał https://example.org/e[elektrokardiogram^] (EKG). To EKG trwa minutę.",
            "POLISH|Pomaga terapia interpersonalna (TIP). Ta TIP trwa rok.",
            "POLISH|Fundusz pracy osób niepełnosprawnych (FP-ON) wspiera firmy. Ten FP-ON działa.",
            "POLISH|Promieniowanie ultrafioletowe (UV) przenika. UV-B parzy.",
            "POLISH|Ten FP-ON działa.",
            "POLISH|Prezes Urzędu Ochrony Danych Osobowych (Prezes UODO) orzekł. Prezes UODO podpisał.",
            "POLISH|Dochód narodowy brutto (DNB, łączny dochód) rośnie. DNB wzrasta.",
            "POLISH|Grafen HSMG (ang. High Strength Metallurgical Graphene) przewodzi. HSMG działa.",
            "POLISH|Przygotuj CSR (Certificate Signing Request). Wyślij CSR.",
            "ENGLISH|The ZUS (Zakład Ubezpieczeń Społecznych) pays. The ZUS works."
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
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, language, acronym, acronym)
            ),
            raised.stream().map(Finding::message).distinct().toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|Introduce 'CFS' as 'chronic fatigue syndrome (CFS)'"
                + "|Rest helps with chronic fatigue syndrome, or CFS. The CFS fades.",
            "ENGLISH|Introduce 'PIRA' as 'Programme for International Reading Assessment (PIRA)'"
                + "|PIRA (Programme for International Reading Assessment) tests pupils. PIRA runs yearly.",
            "ENGLISH|Introduce 'CVD' as 'chemical vapor deposition (CVD)'"
                + "|Labs grow films (CVD, chemical vapor deposition). The CVD runs hot.",
            "POLISH|Wprowadź 'PKB' w postaci 'produkt krajowy brutto (PKB)'"
                + "|Porównaj produkt krajowy brutto, czyli PKB. To PKB rośnie.",
            "POLISH|Wprowadź 'ZUS' w postaci 'Zakład Ubezpieczeń Społecznych (ZUS)'"
                + "|ZUS (Zakład Ubezpieczeń Społecznych) wypłaca świadczenia. ZUS działa."
        }
    )
    void namesTheEstablishedFormOnceForAVariant(Language language, String message, String prose) {
        assertEquals(List.of(message), this.raised(language, prose).stream().map(Finding::message).toList());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|FTO|2|The Director of the Fair Trading Office (Chair FTO) rules. The Director FTO signs.",
            "ENGLISH|GNI|2|GNI is gross national income. GNI grows.",
            "ENGLISH|GNI|1|The aim (see GNI) is clear.",
            "POLISH|UODO|2|Prezes Urzędu Ochrony Danych Osobowych (Dyrektor UODO) orzekł. Prezes UODO podpisał.",
            "POLISH|UODO|2|UODO to Urząd Ochrony Danych Osobowych. UODO działa.",
            "POLISH|DNB|1|Cel (zob. DNB) jest jasny."
        }
    )
    void namesTheEstablishedFormForAnotherIntroduction(Language language, String acronym, int uses, String prose) {
        List<Finding> raised = this.raised(language, prose);
        assertEquals(uses, raised.size());
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, language, acronym, acronym)
            ), raised.stream().map(Finding::message).distinct().toList()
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
