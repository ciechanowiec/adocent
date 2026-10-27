package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.EnglishText;
import eu.ciechanowiec.adocent.rule.PolishText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class JournalSentenceSpacingTest {

    @Test
    void keepsWrappedJournalAddressesWithinTheirNativeOwner(@TempDir Path root) {
        String journal = "Dz.Urz. UE L 169\nz 30 czerwca 2017 r., s. 46";
        SentenceSpacing check = new SentenceSpacing(new Vocabulary(Set.of()));
        for (Language language : Language.values()) {
            assertWrappedJournal(root, language, journal, check);
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"* Dz.Urz. UE L 169\n* z 30 czerwca 2017 r., s. 46",
            "|===\n|Dz.Urz. UE L 169 |z 30 czerwca 2017 r., s. 46\n|==="}
    )
    void keepsDifferentItemsAndCellsOutsideAJournalSpan(String text, @TempDir Path root) {
        SentenceSpacing check = new SentenceSpacing(new Vocabulary(Set.of()));
        assertEquals(1, new EnglishText(root).checked(check, text).size());
        assertEquals(1, new PolishText(root).checked(check, text).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Dz.Urz. UE L 169 z 30.06.2017, s. 46|0
            Dz.Urz. UE L, 2024/1689 z 12 lipca 2024 r.|0
            Dz.Urz. UE C, C/2025/4390 z 9 września 2025 r.|0
            Dz.U. L, 2024/1967, 15.7.2024|0
            Dz.Urz. UE L, 2024/1689 z 12 lipca 2024 r.Next|1
            Dz.  Urz. UE L 169 z 30 czerwca 2017 r., s. 46|0
            Dz.Urz. Woj. Mazowieckiego z 2026 r. poz. 1|0
            Dz.U. z 2024 r. poz. 18|0
            M.P. z 2023 r. poz. 100|0
            Dz. U. z 2024 r. poz. 18|0
            Dz.Urz. UE|1
            Urz.Next|1
            Koniec.Następne|1
            Koniec.  Następne|1
            Koniec.Następne Dz.Urz. UE L 169 z 30.06.2017, s. 46|1
            Dz.Urz. UE L 169 z 30.06.2017, s. 46. Koniec.Następne|1
            """
    )
    void confinesTheJournalExceptionToRecognizedAddressSpans(String text, int expected, @TempDir Path root) {
        for (Language language : Language.values()) {
            assertJournalSpacing(root, language, text, expected);
        }
    }

    private static void assertWrappedJournal(Path root, Language language, String journal, SentenceSpacing check) {
        assertEquals(
            0, (language == Language.ENGLISH
                ? new EnglishText(root).checked(check, journal)
                : new PolishText(root).checked(check, journal)).size()
        );
        assertEquals(
            1, (language == Language.ENGLISH
                ? new EnglishText(root).checked(check, journal + ". End.Next")
                : new PolishText(root).checked(check, journal + ". Koniec.Następne")).size()
        );
        assertEquals(
            1, (language == Language.ENGLISH
                ? new EnglishText(root).checked(check, journal.replace("\n", "\n\n"))
                : new PolishText(root).checked(check, journal.replace("\n", "\n\n"))).size()
        );
    }

    private static void assertJournalSpacing(Path root, Language language, String text, int expected) {
        SentenceSpacing check = new SentenceSpacing(new Vocabulary(Set.of()));
        assertEquals(
            expected, (language == Language.ENGLISH ? new EnglishText(root).checked(check, text)
                : new PolishText(root).checked(check, text)).size(), language + ": " + text
        );
    }
}
