package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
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
import org.junit.jupiter.params.provider.ValueSource;

class PolishControlLabelTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kliknij przycisk _Zaloguj się_.", "Wybierz przycisk __Wyloguj się__.",
            "Użytkownik wybiera przycisk _Zaloguj się_.", "Menu zawiera pozycję _Wyloguj się_.",
            "Przycisk _Zaloguj się_ otwiera formularz.", "Pozycja _Wyloguj się_ kończy sesję.",
            "Wybierz opcję _Zapisz jako_.", "Kliknij przycisk _Moje konto_.",
            "Wybierz polecenie _Usuń konto_.", "Użyj przycisku _Zaloguj się_.",
            "Pod przyciskiem _Zaloguj się_ jest pole tekstowe.", "Otwórz zakładkę _Moje konto_.",
            "Kliknij odnośnik _Zarejestruj się_.", "Wybierz element _Wyloguj się_.",
            "Wybierz pozycję menu _Wyloguj się_.", "Wybierz przyciski _Zaloguj się_.",
            "[[konto]]Przycisk _Zaloguj się_ otwiera formularz.",
            "Kliknij przycisk xref:#konto[_Zaloguj się_].",
            "Kliknij przycisk xref:#konto[__Moje konto__].",
            "Przycisk xref:#konto[_Zaloguj się_] otwiera formularz."
        }
    )
    void acceptsPolishLabelsAndInflectedControlNouns(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wędrował sam po lesie i o mało nie zgubił się.",
            "Kliknij przycisk Zaloguj się.", "Kliknij przycisk _zaloguj się_.",
            "Przeczytaj zdanie _Zaloguj się_.", "Kliknij _przycisk Zaloguj się_.",
            "Kliknij przycisk _Zaloguj_ się."
        }
    )
    void retainsReflexiveOrderChecksOutsideRecognizedLabels(String prose, @TempDir Path workspace) {
        assertFalse(findings(workspace, prose, "SIE_SENT_END").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Porozmawiaj z Naszymi konsultantami!", "Kliknij przycisk Moje konto.",
            "Przeczytaj zdanie _Moje konto_.", "Kliknij przycisk _Otwórz teraz Moje konto_."
        }
    )
    void retainsCapitalizationChecksOutsideTheLabelOpening(String prose, @TempDir Path workspace) {
        assertFalse(findings(workspace, prose, "ZBEDNA_WIELKA_LITERA_TY").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Kupiłem wino chciałem też pić wodę.", "Przycisk Zaloguj się otwiera formularz.",
            "Przycisk _Zaloguj się otwiera formularz_.",
            "Przycisk _Zaloguj się_ otwiera formularz zamyka menu.",
            "Przycisk _Moje konto_ zniknął użytkownik płakał.",
            "Marek będzie szukać okularów a Jurek pomoże Romanowi odrabiać lekcje."
        }
    )
    void retainsGenuineClauseFindingsInsideAndAroundLabels(String prose, @TempDir Path workspace) {
        assertFalse(findings(workspace, prose, "ZDANIA_ZLOZONE").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Status wniosku można sprawdzić w zakładce _Zarządzaj adresami_.",
            "Status wniosku trzeba sprawdzić w zakładce _Zarządzaj adresami_.",
            "Status warto sprawdzić w zakładce _Zarządzaj adresami_.",
            "Można kliknąć przycisk _Zaloguj się_.", "Trzeba kliknąć przycisk _Zaloguj się_.",
            "Konto można usunąć poleceniem _Usuń konto_.", "Konto trzeba usunąć poleceniem _Usuń konto_."
        }
    )
    void readsTheVerbOfAPolishLabelAfterAnImpersonalPredicate(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), findings(workspace, prose, "ZDANIA_ZLOZONE"), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Trzeba kupić wino można narwać owoców w ogrodzie.",
            "Trzeba kupić wino można otworzyć zakładkę _Zarządzaj adresami_.",
            "Można kupić wino trzeba otworzyć zakładkę _Zarządzaj adresami_.",
            "Można kliknąć przycisk _Zaloguj się_ formularz zamyka menu.",
            "Trzeba kliknąć przycisk _Zaloguj się_ formularz zamyka menu.",
            "Status można sprawdzić w zakładce Zarządzaj adresami.",
            "Status trzeba sprawdzić w zakładce _zarządzaj adresami_."
        }
    )
    void retainsGenuineClauseFindingsAroundALabelAfterAnImpersonalPredicate(String prose, @TempDir Path workspace) {
        assertFalse(findings(workspace, prose, "ZDANIA_ZLOZONE").isEmpty(), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "You can check the status on the _Manage addresses_ tab.",
            "You need to check the status on the _Manage addresses_ tab.",
            "You can open the _Account settings_ tab.", "You can delete the account with the _Delete account_ command."
        }
    )
    void leavesTheEquivalentEnglishLabelsAfterAModalUnreported(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, prose, Language.ENGLISH), prose);
    }

    @Test
    void retainsSpellingInsideALabelAfterAnImpersonalPredicate(@TempDir Path workspace) {
        String prose = "Status można sprawdzić w zakładce _Zarzadzaj adresami_.";
        List<LanguageToolFinding> findings = findings(workspace, prose, "MORFOLOGIK_RULE_PL_PL");
        assertEquals(1, findings.size());
        assertEquals(prose.indexOf("Zarzadzaj") + 1, findings.getFirst().finding().span().startColumn());
    }

    @Test
    void retainsSpellingAndSourceCoordinatesInsideALabel(@TempDir Path workspace) {
        String prose = "[[konto]]Kliknij przycisk __Zalogój się__.";
        List<LanguageToolFinding> findings = findings(workspace, prose, "MORFOLOGIK_RULE_PL_PL");
        assertEquals(1, findings.size());
        assertEquals(prose.indexOf("Zalogój") + 1, findings.getFirst().finding().span().startColumn());
    }

    @Test
    void retainsAnIndependentGrammarErrorBesideALabel(@TempDir Path workspace) {
        String prose = "Kliknij przycisk _Zaloguj się_. Porozmawiaj z Naszymi konsultantami!";
        assertEquals(1, findings(workspace, prose, "ZBEDNA_WIELKA_LITERA_TY").size());
    }

    private static List<LanguageToolFinding> findings(Path workspace, String prose, String rule) {
        return raised(workspace, prose).stream().filter(finding -> rule.equals(finding.rule().name())).toList();
    }

    private static List<LanguageToolFinding> raised(Path workspace, String prose) {
        return raised(workspace, prose, Language.POLISH);
    }

    @SneakyThrows
    private static List<LanguageToolFinding> raised(Path workspace, String prose, Language language) {
        Path input = workspace.resolve(language == Language.POLISH ? "document.pl.adoc" : "document.adoc");
        Files.writeString(input, "= Dokument\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        return new LanguageToolCheck(
            new DocumentParse(repository, repository.required(input), language).parsed(),
            new Vocabulary(Set.of())
        ).raised();
    }
}
