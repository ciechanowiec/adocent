package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.rule.prose.precision.Nonwords;
import eu.ciechanowiec.adocent.rule.prose.precision.Slang;
import eu.ciechanowiec.adocent.rule.prose.precision.Uncomparables;
import eu.ciechanowiec.adocent.rule.prose.voice.Apologizing;
import eu.ciechanowiec.adocent.rule.prose.voice.Cursing;
import eu.ciechanowiec.adocent.rule.prose.voice.OffensiveTerms;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * How the slang, profanity, slur, nonstandard-form, absolute-adjective and apology lists read a
 * Polish document.
 *
 * <p>Each rule reads the corpus of the document language. The accepted sentences carry ordinary
 * Polish that shares a stem or a word with an entry, which the corpus has to leave alone.
 */
class PolishVocabularyTest {

    @TempDir
    private Path root;

    static Stream<Arguments> rejected() {
        return Stream.of(
            Arguments.of(new Slang(), "Nwm, czy zapis się powiódł."),
            Arguments.of(new Cursing(), "Ten kurwa plik znowu zniknął."),
            Arguments.of(new OffensiveTerms(), "Zespół nazwał go czarnuchem."),
            Arguments.of(new Nonwords(), "Wczoraj poszłem do biura."),
            Arguments.of(new Nonwords(), "Opis jest przekonywujący."),
            Arguments.of(new Nonwords(), "Remont trwał półtorej roku."),
            Arguments.of(new Uncomparables(), "To bardzo optymalne ustawienie."),
            Arguments.of(new Uncomparables(), "To najoptymalniejsze ustawienie."),
            Arguments.of(new Uncomparables(), "Kod działa bardziej idealnie niż wcześniej."),
            Arguments.of(new Uncomparables(), "Ta kopia jest najmniej kompletna."),
            Arguments.of(new Apologizing(), "Potrzebne są dalsze badania."),
            Arguments.of(new Apologizing(), "Wynik wymaga dalszych badań.")
        );
    }

    static Stream<Arguments> accepted() {
        return Stream.of(
            Arguments.of(new Slang(), "Nie wiem, czy zapis się powiódł."),
            Arguments.of(new Cursing(), "Protokół obsługuje dupleks i szyfr cipher."),
            Arguments.of(new OffensiveTerms(), "Ciotka odwiedziła Szwabię."),
            Arguments.of(new Nonwords(), "Wczoraj poszłam do biura, a on wyszedł."),
            Arguments.of(new Nonwords(), "Czynsz jest płatny do dziesiątego dnia każdego miesiąca."),
            Arguments.of(new Nonwords(), "Wynajmujący podnosi czynsz raz w roku."),
            Arguments.of(new Uncomparables(), "To bardzo dobre i jedyne ustawienie."),
            Arguments.of(new Uncomparables(), "Kod działa zupełnie inaczej niż wcześniej."),
            Arguments.of(new Uncomparables(), "Przekrój musi być większy o co najmniej jedną trzecią."),
            Arguments.of(new Uncomparables(), "Najwyższy dobowy opad wyniósł 58 milimetrów."),
            Arguments.of(new Uncomparables(), "Kopia pełna obejmuje cały dysk."),
            Arguments.of(new Apologizing(), "Badania trwały dwa lata."),
            Arguments.of(new Apologizing(), "Serwer potrzebuje 8 GB pamięci."),
            Arguments.of(new Apologizing(), "Pomiary warto powtórzyć w przyszłym roku.")
        );
    }

    @ParameterizedTest
    @MethodSource("rejected")
    void objectsToTheWordingOfItsCorpus(BuiltInCheck check, String text) {
        assertEquals(1, this.polish(check, text).size(), text);
    }

    @ParameterizedTest
    @MethodSource("accepted")
    void leavesOrdinaryPolishAlone(BuiltInCheck check, String text) {
        assertEquals(List.of(), this.polish(check, text), text);
    }

    private List<Finding> polish(BuiltInCheck check, String text) {
        return new LanguageText(this.root, Language.POLISH).checked(check, text);
    }
}
