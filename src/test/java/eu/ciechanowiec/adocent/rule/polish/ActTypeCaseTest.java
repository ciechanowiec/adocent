package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ActTypeCaseTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Wymóg wynika z Umowy międzynarodowej z 2 maja 2020 r.|umowy
            Wymóg określono Rozporządzeniem z mocą ustawy z 2 maja 2020 r.|rozporządzeniem
            Wymóg ustalono Ustawami o podatkach.|ustawami
            Wymóg wynika z Ustawy o fundacji rodzinnej.|ustawy
            Fundacje reguluje Ustawa o fundacji rodzinnej.|ustawa
            Wymóg wynika z Rozporządzenia Ministra Finansów.|rozporządzenia
            Wymóg określa Dyrektywa Parlamentu Europejskiego i Rady.|dyrektywa
            Wymóg określa Decyzja Rady Ministrów.|decyzja
            Wymóg wynika z kodeksu spółek handlowych.|Kodeksu
            Wymóg wynika z konstytucji Rzeczypospolitej Polskiej.|Konstytucji
            Wymóg wynika z ordynacji podatkowej.|Ordynacji
            Wymóg wynika z prawa upadłościowego (p.u.).|Prawa
            Wymóg wynika z traktatu o funkcjonowaniu Unii Europejskiej.|Traktatu
            """
    )
    void preservesInflectionWhileRepairingOnlyTheHeadCase(String body, String replacement, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new ActTypeCase(), body);
        assertEquals(1, found.size(), found.toString());
        assertEquals(Optional.of(replacement), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Ustawa o fundacji rodzinnej reguluje fundacje.",
            "To przepis. Ustawa o fundacji rodzinnej reguluje fundacje.",
            "== Ustawa o fundacji rodzinnej", ". Ustawa o fundacji rodzinnej reguluje fundacje.",
            "Fundacje reguluje ustawa o fundacji rodzinnej.",
            "Przepis wynika z Kodeksu cywilnego.",
            "Spółki reguluje ustawa z 15 września 2000 r. - Kodeks spółek handlowych.",
            "Prawo jest ważne. Decyzja zapadła. Ustawa obowiązuje.", "Każdy ma prawo do odpoczynku.",
            "To prawo pracy.", "To prawo Newtona.", "Zgodzili się prawie wszyscy.",
            "Treść statutu spółki określają wspólnicy.", "Zarząd stosuje regulamin pracy.",
            "Ustawa o fundacji rodzinnej\nreguluje fundacje.", "Wzór `Ustawa o fundacji rodzinnej` zachowuje zapis."
        }
    )
    void acceptsSentenceAndNativeOwnerOpeningsAndOrdinaryWords(String body, @TempDir Path root) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new ActTypeCase(), body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". https://example.pl/opinia.pdf[Ustawa o fundacji rodzinnej^]",
            "* https://example.pl/akt[Ustawa o fundacji rodzinnej^] reguluje fundacje.",
            "https://example.pl/akt[Ustawa o fundacji rodzinnej^] reguluje fundacje.",
            "To przepis. link:akt.pdf[Ustawa o fundacji rodzinnej] reguluje fundacje.",
            "== https://example.pl/akt[Ustawa o fundacji rodzinnej]"
        }
    )
    void readsTheOpeningOfALinkedTitleFromItsVisibleLabel(String body, @TempDir Path root) {
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(new ActTypeCase(), body), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Fundacje reguluje https://example.pl/akt[Ustawa o fundacji rodzinnej^].",
            "Fundacje reguluje Ustawa o fundacji rodzinnej.",
            "`kod` https://example.pl/akt[Ustawa o fundacji rodzinnej^] obowiązuje.",
            "`kod` Ustawa o fundacji rodzinnej obowiązuje.",
            ". Zobacz https://example.pl/akt[Ustawa o fundacji rodzinnej^]."
        }
    )
    void stillLowercasesALinkedTitleAfterVisibleText(String body, @TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(new ActTypeCase(), body);
        assertEquals(1, found.size(), body);
        assertEquals(Optional.of("ustawa"), found.getFirst().replacement());
    }

    /*
     * A reader sees neither an inline anchor nor the text of a footnote where it is written, so the
     * word after an anchor opening its sentence, or after a footnote closing the previous sentence,
     * opens the sentence. Visible text before the anchor still places the form inside the sentence.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "[[ustawa-o-fundacji]]_Ustawa o fundacji rodzinnej_ reguluje fundacje.|0",
            ". [[ustawa-o-fundacji]]_Ustawa o fundacji rodzinnej_ reguluje fundacje.|0",
            "To przepis. [[ustawa-o-fundacji]]Ustawa o fundacji rodzinnej reguluje fundacje.|0",
            "To przepis.footnote:[Zob. przypis.] Ustawa o fundacji rodzinnej reguluje fundacje.|0",
            "To przepis.footnote:[Zob. przypis.] [[ustawa]]_Ustawa o fundacji rodzinnej_ reguluje fundacje.|0",
            "Fundacje reguluje [[ustawa-o-fundacji]]_Ustawa o fundacji rodzinnej_.|1",
            "To przepis.footnote:[Zob. przypis.] `kod` Ustawa o fundacji rodzinnej obowiązuje.|1",
            "Fundacje.footnote:[Zob. przypis.] reguluje Ustawa o fundacji rodzinnej.|1"
        }
    )
    void readsTheOpeningAfterAnAnchorOrAFootnote(String body, int expected, @TempDir Path root) {
        assertEquals(expected, new LanguageText(root, Language.POLISH).checked(new ActTypeCase(), body).size(), body);
    }
}
