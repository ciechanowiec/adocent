package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * An act in the closed catalog of established names is cited by that name and by no variant.
 */
class EstablishedActNameTest {

    private static final String RODO_TITLE = "Rozporządzenie Parlamentu Europejskiego i Rady (UE) 2016/679 "
        + "z 27 kwietnia 2016 r. w sprawie ochrony osób fizycznych w związku z przetwarzaniem danych osobowych "
        + "i w sprawie swobodnego przepływu takich danych oraz uchylenia dyrektywy 95/46/WE (RODO) chroni dane.";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zgodnie z art. 94 Konstytucji ustawa obowiązuje.",
            "Przepisy art. 2 i 7 Konstytucji wiążą organy.",
            "Sąd stosuje art. 8 ust. 2 Konstytucji bezpośrednio.",
            "Sąd zastosował art. 32 ust. 1 Konstytucja wprost.",
            "Sąd porównał art. 2 Konstytucji RPA z prawem krajowym."
        }
    )
    void acceptsTheConstitutionByItsNameInEveryCase(String body, @TempDir Path root) {
        assertEquals(List.of(), abbreviations(root, body), body);
        assertEquals(List.of(), references(root, body), body);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Zgodnie z art. 2 Konstytucji RP państwo jest demokratyczne.|Konstytucji|Konstytucji RP
            Według art. 7 Konstytucji Rzeczypospolitej Polskiej organy działają.|Konstytucji|\
            Konstytucji Rzeczypospolitej Polskiej
            Według art. 7 Konstytucji Rzeczpospolitej Polskiej organy działają.|Konstytucji|\
            Konstytucji Rzeczpospolitej Polskiej
            Sąd ocenił zgodność z art. 32 Konstytucją RP.|Konstytucją|Konstytucją RP
            Zgodnie z art. 94 konstytucji ustawa obowiązuje.|Konstytucji|konstytucji
            """
    )
    void namesTheConstitutionAloneInsteadOfAVariant(
        String body, String name, String variant, @TempDir Path root
    ) {
        List<Finding> found = abbreviations(root, body);
        assertEquals(
            List.of("Write '%s' instead of '%s'".formatted(name, variant)),
            found.stream().map(Finding::message).toList()
        );
        assertEquals(Optional.of(name), found.getFirst().replacement());
        assertEquals(body.indexOf(variant) + 1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Art. 8 K.R.P. dotyczy nadrzędności.", "Zgodnie z art. 8 KRP przepis obowiązuje.",
            "Konstytucja Rzeczypospolitej Polskiej (k.r.p.) określa ustrój."
        }
    )
    void namesTheConstitutionInsteadOfItsLetters(String body, @TempDir Path root) {
        List<Finding> found = abbreviations(root, body);
        assertEquals(1, found.size(), found.toString());
        assertEquals(
            "Name the act 'Konstytucja', its established name, in its grammatical case, instead of '%s'"
                .formatted(body.replaceAll(".*?(K\\.R\\.P\\.|KRP|k\\.r\\.p\\.).*", "$1")),
            found.getFirst().message()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            " Zgodnie z art. 6 ust. 1 lit. f RODO administrator przetwarza dane.",
            " Administrator stosuje RODO.",
            "\n\n== Obowiązki\n\nZgodnie z art. 33 RODO administrator zgłasza naruszenie."
        }
    )
    void acceptsTheRegulationNameAfterItsFullTitle(String use, @TempDir Path root) {
        assertEquals(List.of(), abbreviations(root, RODO_TITLE + use));
        assertEquals(List.of(), references(root, RODO_TITLE + use));
    }

    @Test
    void acceptsAnIntroductionWhoseLettersSpellTheName(@TempDir Path root) {
        assertEquals(
            List.of(), abbreviations(
                root, "Ogólne rozporządzenie o ochronie danych osobowych (RODO) chroni dane. "
                    + "Zgodnie z art. 6 RODO administrator przetwarza dane."
            )
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Zgodnie z art. 7 r.o.d.o. zgoda jest dobrowolna.|r.o.d.o.
            Zgodnie z art. 9 Rodo dane są chronione.|Rodo
            Zgodnie z art. 9 R.O.D.O. dane są chronione.|R.O.D.O.
            """
    )
    void namesTheRegulationInsteadOfAVariant(String use, String variant, @TempDir Path root) {
        assertEquals(
            List.of("Write 'RODO' instead of '%s'".formatted(variant)),
            abbreviations(root, RODO_TITLE + " " + use).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Zgodnie z art. 6 RODO administrator przetwarza dane.", "Klauzula informacyjna RODO obowiązuje."}
    )
    void asksForTheRegulationsIntroductionBeforeItsName(String body, @TempDir Path root) {
        assertEquals(
            List.of(
                "Introduce 'RODO' in parentheses directly after the full title of the act numbered '2016/679' "
                    + "before using it"
            ), abbreviations(root, body).stream().map(Finding::message).toList()
        );
    }

    @Test
    void refusesTheRegulationsNameAfterAnotherTitle(@TempDir Path root) {
        assertEquals(
            List.of("'RODO' names the act numbered '2016/679'; write that act's full title before '(RODO)'"),
            abbreviations(root, "Rozporządzenie Ministra Zdrowia w sprawie badań (RODO) określa zasady.").stream()
                .map(Finding::message).toList()
        );
    }

    @Test
    void repeatsTheRegulationsIntroductionInEachSectionWhenTheSettingAsks(@TempDir Path root) {
        List<Finding> found = new LanguageText(root, Language.POLISH).checked(
            new ActAbbreviation(true), RODO_TITLE + "\n\n== Obowiązki\n\nZgodnie z art. 33 RODO administrator działa."
        );
        assertEquals(1, found.size(), found.toString());
        assertTrue(found.getFirst().message().contains("another section"));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Zgodnie z art. 361 Kodeksu cywilnego dłużnik odpowiada.|art. 361
            Zgodnie z art. 5 Ustawy o PIT przychód podlega opodatkowaniu.|art. 5
            Na podstawie art. 18 ustawy z 21 czerwca 2001 r. o ochronie praw lokatorów sąd orzekł.|art. 18
            """
    )
    void asksForTheAbbreviationInsteadOfTheActsTitle(String body, String reference, @TempDir Path root) {
        assertEquals(
            List.of(
                ("End '%s' with the act's abbreviation instead of its title: use the abbreviation introduced "
                    + "for this act, or introduce one in parentheses after its full title").formatted(reference)
            ), references(root, body).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zgodnie z art. 33 ust. 1 rozporządzenia 2016/679 administrator zgłasza naruszenie.",
            "Zgodnie z art. 33 ust. 1 rozporządzenia Parlamentu Europejskiego i Rady (UE) 2016/679 "
                + "z 27 kwietnia 2016 r. administrator zgłasza naruszenie."
        }
    )
    void asksForTheEstablishedNameInsteadOfTheRegulationsTitle(String body, @TempDir Path root) {
        assertEquals(
            List.of("End 'art. 33 ust. 1' with 'RODO', the established name of this act, instead of its title"),
            references(root, body).stream().map(Finding::message).toList()
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '"',
        textBlock = """
            Zgodnie z art. 361 xref:#kc[Kodeksu cywilnego] dłużnik odpowiada.|the act's abbreviation
            Zgodnie z art. 6 xref:#rodo[RODO] administrator przetwarza dane.|'RODO', the established name of this act,
            """
    )
    void asksForTheReferenceNameInsteadOfACrossReferenceToTheDefinition(
        String sentence, String form, @TempDir Path root
    ) {
        String body = "[[kc]]_Kodeks cywilny_ to ustawa.\n\n[[rodo]]_RODO_ to rozporządzenie.\n\n" + sentence;
        List<String> found = references(root, body).stream().map(Finding::message).toList();
        assertEquals(1, found.size(), found.toString());
        assertEquals(
            "End '%s' with %s instead of a cross-reference to its definition".formatted(
                sentence.replaceAll(".*?(art\\. [0-9]+).*", "$1"), form
            ), found.getFirst().replaceAll(": use the .*", "")
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Zgodnie z § 10 strony współpracują.|§ 10
            Zgodnie z § 5 ust. 2 Umowy strony współpracują.|§ 5 ust. 2
            Recenzje opisuje § 9 Regulaminu.|§ 9
            """
    )
    void offersAnXrefForTheDocumentsOwnProvision(String body, String reference, @TempDir Path root) {
        assertEquals(
            List.of(
                ("Add the cited act's abbreviation immediately after '%s', "
                    + "or link the document's own provision with an xref").formatted(reference)
            ), references(root, body).stream().map(Finding::message).toList()
        );
    }

    @Test
    void acceptsAnXrefToTheDocumentsOwnProvision(@TempDir Path root) {
        assertEquals(
            List.of(), references(
                root, "[[par-5]]\n== Współpraca\n\nStrony współpracują.\n\n"
                    + "== Zakończenie\n\nZgodnie z xref:#par-5[§ 5] strony kończą współpracę."
            )
        );
    }

    private static List<Finding> abbreviations(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(false), body);
    }

    private static List<Finding> references(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new LegalUnitReference(), body);
    }
}
