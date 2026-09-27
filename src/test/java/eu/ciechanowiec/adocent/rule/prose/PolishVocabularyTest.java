package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.PolishText;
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
            Arguments.of(new Uncomparables(), "To bardzo optymalne ustawienie."),
            Arguments.of(new Uncomparables(), "To najoptymalniejsze ustawienie."),
            Arguments.of(new Uncomparables(), "Kod działa bardziej idealnie niż wcześniej."),
            Arguments.of(new Apologizing(), "Potrzebne są dalsze badania.")
        );
    }

    static Stream<Arguments> accepted() {
        return Stream.of(
            Arguments.of(new Slang(), "Nie wiem, czy zapis się powiódł."),
            Arguments.of(new Cursing(), "Protokół obsługuje dupleks i szyfr cipher."),
            Arguments.of(new OffensiveTerms(), "Ciotka odwiedziła Szwabię."),
            Arguments.of(new Nonwords(), "Wczoraj poszłam do biura, a on wyszedł."),
            Arguments.of(new Uncomparables(), "To bardzo dobre i jedyne ustawienie."),
            Arguments.of(new Uncomparables(), "Kod działa zupełnie inaczej niż wcześniej."),
            Arguments.of(new Apologizing(), "Badania trwały dwa lata.")
        );
    }

    @ParameterizedTest
    @MethodSource("rejected")
    void objectsToTheWordingOfItsCorpus(BuiltInCheck check, String text) {
        List<Finding> found = new PolishText(this.root).checked(check, text);
        assertEquals(1, found.size(), text);
    }

    @ParameterizedTest
    @MethodSource("accepted")
    void leavesOrdinaryPolishAlone(BuiltInCheck check, String text) {
        assertEquals(List.of(), new PolishText(this.root).checked(check, text), text);
    }
}
