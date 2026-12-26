package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.rule.prose.fluff.EditingCommentary;
import eu.ciechanowiec.adocent.rule.prose.fluff.Patronizing;
import eu.ciechanowiec.adocent.rule.prose.grammar.BuriedVerb;
import eu.ciechanowiec.adocent.rule.prose.mechanics.ParentheticalInformation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How the rules that read Polish grammar recognize their constructions.
 *
 * <p>Each rule reads a construction the dictionary establishes: a light verb and the noun naming its
 * action, a label on a named task, and a relative clause with a verb enclosed in parentheses. The
 * accepted sentences share words with those constructions without forming them. Mieć miejsce is
 * read beside a link too, while miejsce na, nie ma miejsca and a place named by a genitive or an
 * adjective stay unreported, and so does another light verb in a sentence that holds a link.
 */
class PolishGrammarTest {

    private static final String SOURCES = "\n\n[[zrodla]]\n== Źródła\n\nRejestr wymienia źródła.";

    @TempDir
    private Path root;

    static Stream<Arguments> rejected() {
        return Stream.of(
            Arguments.of(new BuriedVerb(), "Zespół dokonał analizy danych."),
            Arguments.of(new BuriedVerb(), "Kierownik podjął decyzję o wdrożeniu."),
            Arguments.of(new BuriedVerb(), "Przeprowadź weryfikację konfiguracji przed startem."),
            Arguments.of(new BuriedVerb(), "Należy wykonać aktualizację systemu."),
            Arguments.of(new BuriedVerb(), "Najemca dokonuje wpłaty czynszu."),
            Arguments.of(new BuriedVerb(), "Większość przypadków ma miejsce w Afryce."),
            Arguments.of(new BuriedVerb(), "W tym okresie miało miejsce około 7900 erupcji."),
            Arguments.of(new BuriedVerb(), "Udział uczniów może mieć miejsce po szkoleniu."),
            Arguments.of(new BuriedVerb(), "Zdarzenie miało miejsce."),
            Arguments.of(new BuriedVerb(), "Większość przypadków ma miejsce w https://example.com/afryka[Afryce^]."),
            Arguments.of(new Patronizing(), "To zadanie jest proste do wykonania."),
            Arguments.of(new Patronizing(), "Wykonanie tego zadania jest banalne."),
            Arguments.of(new Patronizing(), "Zwrot paczki jest łatwy - wystarczy wykonać prostą procedurę."),
            Arguments.of(new Patronizing(), "Zwracanie paczki jest łatwe - wystarczy wykonać procedurę."),
            Arguments.of(new Patronizing(), "Wymiana żarówek jest łatwa - wystarczy wykonać procedurę."),
            Arguments.of(new ParentheticalInformation(), "Serwer (który obsługuje zapytania) uruchamia się rano."),
            Arguments.of(new ParentheticalInformation(), "Plik (którego nikt nie otwierał) trafił do archiwum.")
        );
    }

    static Stream<Arguments> accepted() {
        return Stream.of(
            Arguments.of(new BuriedVerb(), "Zespół dokonał szczegółowej analizy danych."),
            Arguments.of(new BuriedVerb(), "Zespół dokonał analizy statystycznej."),
            Arguments.of(new BuriedVerb(), "Przewodnik przeprowadził gości przez muzeum."),
            Arguments.of(new BuriedVerb(), "Analiza danych trwała dwa dni."),
            Arguments.of(new BuriedVerb(), "Drobne naprawy najemca wykonuje sam."),
            Arguments.of(new BuriedVerb(), "Najemca zgłasza awarię instalacji wodnej."),
            Arguments.of(new BuriedVerb(), "Najemca wpłaca czynsz na rachunek bankowy."),
            Arguments.of(new BuriedVerb(), "Bagażnik ma miejsce na dwie walizki."),
            Arguments.of(new BuriedVerb(), "W sali nie ma miejsca dla gości."),
            Arguments.of(new BuriedVerb(), "Najemca ma miejsce zamieszkania w mieście."),
            Arguments.of(new BuriedVerb(), "Firma ma miejsce parkingowe przy biurze."),
            Arguments.of(new BuriedVerb(), "Zespół zajmuje miejsce w pierwszym rzędzie."),
            Arguments.of(new BuriedVerb(), "Zespół dokonał analizy https://example.com/dane[danych^]."),
            Arguments.of(new BuriedVerb(), "Przypadek `ma miejsce` w Afryce."),
            Arguments.of(new Patronizing(), "Zadanie jest proste."),
            Arguments.of(new Patronizing(), "Algorytm jest prosty do zaimplementowania w każdym języku."),
            Arguments.of(new Patronizing(), "Zwrot paczki jest łatwy."),
            Arguments.of(new Patronizing(), "Ten wzór jest prosty - wystarczy wykonać kroki."),
            Arguments.of(new Patronizing(), "Bardzo szybko jest łatwe - wystarczy wykonać procedurę."),
            Arguments.of(new Patronizing(), "Zwrot pieniędzmi jest łatwy - wystarczy wykonać procedurę."),
            Arguments.of(new Patronizing(), "Zwrot online jest łatwy - wystarczy wykonać procedurę."),
            Arguments.of(new Patronizing(), "Drobne naprawy, takie jak wymiana żarówek, najemca wykonuje sam."),
            Arguments.of(new ParentheticalInformation(), "Produkt krajowy brutto (PKB) wzrósł o 2%."),
            Arguments.of(new ParentheticalInformation(), "Serwer (który obsługuje zapytania)."),
            Arguments.of(new ParentheticalInformation(), "Serwer (którykolwiek z listy) uruchamia się rano.")
        );
    }

    @ParameterizedTest
    @MethodSource("rejected")
    void objectsToTheConstruction(BuiltInCheck check, String text) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(check, text);
        assertEquals(1, found.size(), text);
    }

    @ParameterizedTest
    @MethodSource("accepted")
    void leavesOtherSentencesAlone(BuiltInCheck check, String text) {
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(check, text), text);
    }

    @Test
    @SneakyThrows
    void objectsToAPolishEditingDeclaration() {
        Files.writeString(
            this.root.resolve("README-guideline-writing.adoc"),
            "= Guideline\n\n[[direct-verbs]]\n== Direct Verbs\n\nVerbs are direct.\n"
        );
        String body = "== Wstęp\n\nZredaguję sekcję xref:#zrodla[Źródła] zgodnie z "
            + "xref:README-guideline-writing.adoc#direct-verbs[wytycznymi]." + SOURCES;
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new EditingCommentary(), body);
        assertEquals(1, found.size(), found.toString());
    }

    @Test
    void leavesAPolishStatementAboutAnotherDocumentAlone() {
        String body = "== Wstęp\n\nZredaguję sekcję xref:#zrodla[Źródła] zgodnie z uwagami." + SOURCES;
        assertEquals(List.of(), new LanguageText(this.root, Language.POLISH).checked(new EditingCommentary(), body));
    }
}
