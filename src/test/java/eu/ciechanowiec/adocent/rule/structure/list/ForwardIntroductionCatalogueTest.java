package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Synthetic bilingual catalogue of enumeration patterns and the boundaries they must preserve.
 */
class ForwardIntroductionCatalogueTest {

    private static final NumberedProseIntroduction RULE = new NumberedProseIntroduction(new Vocabulary(Set.of()));

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|The following requirements apply.",
            "ENGLISH|The following two rules apply.",
            "ENGLISH|The workshop enforces the following requirements.",
            "ENGLISH|The procedure consists of the following steps.",
            "ENGLISH|The worker goes through the following steps.",
            "ENGLISH|The decision depends on the following conditions.",
            "ENGLISH|The workshop operates according to the following rules.",
            "ENGLISH|The following additional requirements apply.",
            "ENGLISH|The parcel goes through the following checks.",
            "POLISH|Obowiązują następujące wymagania.",
            "POLISH|Obowiązują następujące dwie zasady.",
            "POLISH|Pracownia egzekwuje następujące wymagania.",
            "POLISH|Procedura składa się z następujących kroków.",
            "POLISH|Pracownik przechodzi przez następujące etapy.",
            "POLISH|Decyzja zależy od następujących warunków.",
            "POLISH|Pracownia działa zgodnie z następującymi zasadami.",
            "POLISH|Obowiązują następujące dodatkowe wymagania.",
            "POLISH|Paczka przechodzi przez następujące kontrole."
        }
    )
    void reportsEachDeclaredEnumerationPattern(Language language, String introduction, @TempDir Path root) {
        List<Finding> found = RULE.findings(parsed(root, language, introduction));
        assertEquals(1, found.size());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        assertTrue(found.getFirst().replacement().isEmpty());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|The workers go through the following two steps.",
            "ENGLISH|The worker went through the following phases.",
            "ENGLISH|The procedures consist of the following steps.",
            "ENGLISH|The procedure consisted of the following additional phases.",
            "ENGLISH|The worker goes through the following 2 additional steps.",
            "ENGLISH|The following **additional** requirements apply.",
            "ENGLISH|The worker _goes through_ the following steps.",
            "POLISH|Pracownicy przechodzą przez następujące kroki.",
            "POLISH|Pracownik przechodził przez następujące etapy.",
            "POLISH|Pracownica przechodziła przez następujące etapy.",
            "POLISH|Procedury składają się z następujących kroków.",
            "POLISH|Procedura składała się z następujących dodatkowych kroków.",
            "POLISH|Opis dotyczy następującego dodatkowego warunku.",
            "POLISH|Opis dotyczy następującej dodatkowej zasady.",
            "POLISH|Pracownia podlega następującym dodatkowym wymaganiom.",
            "POLISH|Pracownia działa zgodnie z następującymi dodatkowymi zasadami.",
            "POLISH|Pracownia stosuje następującą dodatkową zasadę.",
            "POLISH|Obowiązują następujące 2 dodatkowe wymagania.",
            "POLISH|Pracownik _przechodzi przez_ następujące etapy."
        }
    )
    void recognizesBoundedInflectionsCountsAndEmphasis(Language language, String introduction, @TempDir Path root) {
        assertEquals(1, RULE.findings(parsed(root, language, introduction)).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "ENGLISH|During the following additional phase, the worker validates parcels.",
            "ENGLISH|Within the following steps, the worker validates parcels.",
            "ENGLISH|The worker waits through the following phases.",
            "ENGLISH|The following additional phase starts tomorrow.",
            "ENGLISH|The following additional phases begin tomorrow.",
            "ENGLISH|The following additional phase began yesterday.",
            "ENGLISH|The following two additional steps occur tomorrow.",
            "ENGLISH|The worker goes through the following steps tomorrow.",
            "ENGLISH|The following unusually strict requirements apply.",
            "ENGLISH|The following additional additional requirements apply.",
            "ENGLISH|The following additional two requirements apply.",
            "ENGLISH|The `following additional requirements` label applies.",
            "ENGLISH|The following `additional` requirements apply.",
            "ENGLISH|The worker `goes` through the following steps.",
            "ENGLISH|The worker goes `quickly` through the following steps.",
            "ENGLISH|The worker 'goes' through the following steps.",
            "POLISH|Podczas następującej dodatkowej fazy pracownik sprawdza paczki.",
            "POLISH|W następującym etapie pracownik sprawdza paczki.",
            "POLISH|Pracownik czeka przez następujące etapy.",
            "POLISH|Następująca dodatkowa faza rozpoczyna się jutro.",
            "POLISH|Następujące dodatkowe fazy rozpoczynają się jutro.",
            "POLISH|Następująca dodatkowa faza rozpoczęła się wczoraj.",
            "POLISH|Następujące dwa dodatkowe etapy trwają godzinę.",
            "POLISH|Obowiązują następujące szczególne wymagania.",
            "POLISH|Obowiązują następujące dodatkowe dodatkowe wymagania.",
            "POLISH|Obowiązują następujące dodatkowe dwa wymagania.",
            "POLISH|Obowiązują `następujące dodatkowe wymagania`.",
            "POLISH|Obowiązują następujące `dodatkowe` wymagania.",
            "POLISH|Pracownik `przechodzi` przez następujące etapy.",
            "POLISH|Pracownik przechodzi `szybko` przez następujące etapy."
        }
    )
    void preservesTemporalProtectedAndUnsupportedWording(Language language, String introduction, @TempDir Path root) {
        assertEquals(List.of(), RULE.findings(parsed(root, language, introduction)));
    }

    @Test
    void preservesDeclaredNamesInsideTheNewPatterns(@TempDir Path root) {
        NumberedProseIntroduction named = new NumberedProseIntroduction(
            new Vocabulary(Set.of("The Following Additional Requirements", "Goes Through"))
        );
        assertEquals(
            List.of(), named.findings(parsed(root, Language.ENGLISH, "The Following Additional Requirements apply."))
        );
        assertEquals(
            List.of(), named.findings(parsed(root, Language.ENGLISH, "Goes Through the following steps."))
        );
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, Language language, String introduction) {
        String items = language == Language.ENGLISH
            ? "\n\n. The worker validates parcels.\n. The scanner verifies labels.\n"
            : "\n\n. Pracownik sprawdza paczki.\n. Skaner odczytuje etykiety.\n";
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Catalogue\n\n" + introduction + items);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), language).parsed();
    }
}
