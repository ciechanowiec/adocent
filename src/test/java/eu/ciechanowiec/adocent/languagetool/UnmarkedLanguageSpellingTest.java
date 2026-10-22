package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A spelling objection to an unmarked word of the other language asking for a language mark.
 */
class UnmarkedLanguageSpellingTest {

    private static final String ENGLISH_WORD = "Mark this English word with [.lang-en] or use a Polish term.";

    private static final String POLISH_WORD = "Mark this Polish word with [.lang-pl] or use an English term.";

    private static final String POLISH_MISSPELLING = "Wykryto prawdopodobny błąd pisowni";

    private static final String ENGLISH_MISSPELLING = "Possible spelling mistake found.";

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Kontroler tworzy nowy workload w klastrze.|workload",
            "Proces działa w kontenerze (ang. container) na węźle.|container",
            "Sidecar uruchamia się przed główną aplikacją.|Sidecar",
            "Zespół omówił harmonogram (schedule) i zadania na kolejny tydzień.|schedule"
        }
    )
    void asksForAnEnglishMarkInPolishText(String body, String word) {
        assertEquals(List.of(new Said(word, ENGLISH_WORD, Optional.empty())), this.said(Language.POLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The lease names the najemca as the payer.|najemca",
            "Each kontener runs one process on the node.|kontener",
            "Umowa states the terms that both parties accept.|Umowa",
            "The form asks for the applicant's wniosek and its date.|wniosek"
        }
    )
    void asksForAPolishMarkInEnglishText(String body, String word) {
        assertEquals(List.of(new Said(word, POLISH_WORD, Optional.empty())), this.said(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kontroler tworzy nowy [.lang-en]#workload# w klastrze.",
            "Proces działa w kontenerze (ang. [.lang-en]_container_) na węźle.",
            "Kontroler tworzy nowe obciążenie w klastrze.",
            "Dane trafiają do poda w klastrze."
        }
    )
    void raisesNothingForMarkedOrSharedWordsInPolishText(String body) {
        assertEquals(List.of(), this.said(Language.POLISH, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The lease names the [.lang-pl]#najemca# as the payer.",
            "Each [.lang-pl]_kontener_ runs one process on the node.",
            "The lease names the tenant as the payer.",
            "The data reaches a pod on the node."
        }
    )
    void raisesNothingForMarkedOrSharedWordsInEnglishText(String body) {
        assertEquals(List.of(), this.said(Language.ENGLISH, body));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Badania pokazały, że phisherzy działają szybko.|phisherzy",
            "Kontroler zarządza wieloma workloadami w klastrze.|workloadami",
            "Kontroler zarzadza zadaniami w klastrze.|zarzadza",
            "Defibrylator AED wisi przy wejściu do budynku.|AED",
            "Jądro kończy proces po błędzie OOM w kontenerze.|OOM"
        }
    )
    void keepsTheMisspellingForAWordNeitherDictionaryAcceptsInPolishText(String body, String word) {
        List<Said> said = this.said(Language.POLISH, body);
        assertEquals(List.of(word), said.stream().map(Said::word).toList());
        assertEquals(POLISH_MISSPELLING, said.getFirst().message());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The najemcas sign the lease before moving in.|najemcas",
            "Each kontenered process runs on the node.|kontenered",
            "The tenant will recieve the lease by mail.|recieve",
            "The lamp emits light at 254 nm inside the chamber.|nm",
            "The form goes to the ZUS office in the city.|ZUS"
        }
    )
    void keepsTheMisspellingForAWordNeitherDictionaryAcceptsInEnglishText(String body, String word) {
        List<Said> said = this.said(Language.ENGLISH, body);
        assertEquals(List.of(word), said.stream().map(Said::word).toList());
        assertEquals(ENGLISH_MISSPELLING, said.getFirst().message());
    }

    @SneakyThrows
    private List<Said> said(Language language, String body) {
        Path file = this.root.resolve("document.adoc");
        String text = (language == Language.POLISH ? "= Dokument" : "= Document") + "\n\n" + body + "\n";
        Files.writeString(file, text);
        ProjectRepository repository = new ProjectRepository(this.root);
        RuleId spelling = RuleId.of(
            "LanguageTool", language == Language.POLISH ? "MORFOLOGIK_RULE_PL_PL" : "MORFOLOGIK_RULE_EN_US"
        );
        String line = text.lines().toList().get(2);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(file), language).parsed(), new Vocabulary(Set.of())
        ).raised().stream()
            .filter(finding -> spelling.equals(finding.rule()))
            .map(LanguageToolFinding::finding)
            .map(finding -> Said.of(line, finding))
            .toList();
    }

    private record Said(String word, String message, Optional<String> replacement) {

        static Said of(String line, Finding finding) {
            return new Said(
                line.substring(finding.span().startColumn() - 1, finding.span().endColumn()),
                finding.message(), finding.replacement()
            );
        }
    }
}
