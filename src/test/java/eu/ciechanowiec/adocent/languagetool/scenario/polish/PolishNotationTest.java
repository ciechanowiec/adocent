package eu.ciechanowiec.adocent.languagetool.scenario.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the grammar check reads a point reference and an ending written in parentheses.
 *
 * <p>A Polish point reference closes its designation with a parenthesis that has no mate, as in
 * {@code lit. f)}. An English one encloses it, as in {@code Article 6(1)(f)}, so the counterpart of an
 * accepted Polish reference is an accepted English one, and a lone parenthesis outside a reference
 * stays reported in both languages. An ending in parentheses is left to the convention check in both
 * languages: the grammar check reports neither {@code pracowałeś(-aś)} nor {@code container(s)}.
 */
class PolishNotationTest {

    private static final String POLISH_BRACKETS = "PL_UNPAIRED_BRACKETS";

    private static final String ENGLISH_BRACKETS = "EN_UNPAIRED_BRACKETS";

    private static final String POLISH_SPELLING = "MORFOLOGIK_RULE_PL_PL";

    private static final String ENGLISH_SPELLING = "MORFOLOGIK_RULE_EN_US";

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @TempDir
    private Path workspace;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Przetwarzanie opiera się na art. 6 ust. 1 lit. f) rozporządzenia.",
            "Wymóg wynika z pkt 3) regulaminu.", "Termin określa art. 12 pkt 32a) ustawy.",
            "Zastosuj ppkt b) tego punktu.", "Zgoda wynika z art. 9 ust. 2 lit. a) oraz art. 6 ust. 1 lit. b).",
            "Stosuje się art. 7 2) ustawy.", "Wyjątek opisuje lit. h) tego ustępu.",
            "Przepis ust. 4) dotyczy najmu."
        }
    )
    void readsAPolishPointReferenceAsNoStrayBracket(String prose) {
        assertFalse(this.rulesOf(prose, Language.POLISH).contains(POLISH_BRACKETS), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Wyjątek opisuje lit. h) tego ustępu.", "Wyjątki opisują lit. h) oraz lit. i) tego ustępu."}
    )
    void readsTheLetterOfAPolishPointReferenceAsNoMisspelling(String prose) {
        assertEquals(List.of(), this.rulesOf(prose, Language.POLISH), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The exception is described in point (h) of this paragraph.",
            "The exceptions are described in points (h) and (i) of this paragraph."
        }
    )
    void readsTheLetterOfAnEnglishPointReferenceAsNoMisspelling(String prose) {
        assertFalse(this.rulesOf(prose, Language.ENGLISH).contains(ENGLISH_SPELLING), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Processing relies on Article 6(1)(f) of the regulation.",
            "The requirement follows from point (3) of the terms.",
            "The deadline is set by Article 12(32a) of the act.",
            "Apply subpoint (b) of this point.", "Consent follows from Article 9(2)(a) and Article 6(1)(b).",
            "Article 7(2) of the act applies.", "The exception is described in point (h) of this paragraph.",
            "Paragraph (4) concerns leases."
        }
    )
    void readsAnEnglishPointReferenceAsNoStrayBracket(String prose) {
        assertFalse(this.rulesOf(prose, Language.ENGLISH).contains(ENGLISH_BRACKETS), prose);
    }

    /*
     * The comma closes the clause that holds the reference, so a reading that put a number where the
     * designation stands would object to a comma before the conjunction that the author placed right.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "Osoba cofnęła zgodę, na której opiera się przetwarzanie zgodnie z art. 6 ust. 1 lit. a), "
                + "i nie ma innej podstawy.",
            "Osoba cofnęła zgodę, na której opiera się przetwarzanie zgodnie z pkt 3), i nie ma innej podstawy."
        }
    )
    void readsThePunctuationAfterAPolishPointReferenceAsWritten(String prose) {
        assertEquals(List.of(), this.rulesOf(prose, Language.POLISH), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The person withdrew the consent on which processing under Article 6(1)(a) is based, "
                + "and no other basis exists.",
            "The person withdrew the consent on which processing under point (3) is based, and no other basis exists."
        }
    )
    void readsThePunctuationAfterAnEnglishPointReferenceAsWritten(String prose) {
        assertFalse(this.rulesOf(prose, Language.ENGLISH).contains(ENGLISH_BRACKETS), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Opis znajdziesz w przypisie (zob. art. 6 ustawy.", "Lista kontenera) jest pusta.",
            "Zgoda wynika z art. 6 ust. 1 lit. a) lub f) rozporządzenia.",
            "Przetwarzanie opiera się na lit.f) przepisu.",
            "Przetwarzanie opiera się na lit. abc) przepisu.",
            "Przetwarzanie opiera się na punkcie f) przepisu."
        }
    )
    void raisesAPolishBracketOutsideAPointReference(String prose) {
        assertTrue(this.rulesOf(prose, Language.POLISH).contains(POLISH_BRACKETS), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The description is in the note (see Article 6 of the act.", "The container list) is empty.",
            "Consent follows from Article 6(1)(a) or f) of the regulation.",
            "Processing relies on point f) of the provision."
        }
    )
    void raisesAnEnglishBracketOutsideAPointReference(String prose) {
        assertTrue(this.rulesOf(prose, Language.ENGLISH).contains(ENGLISH_BRACKETS), prose);
    }

    /*
     * A label typed at the start of a paragraph is read as LanguageTool reads any label opening a
     * sentence, and an empty attribute written before it renders nothing, so it changes nothing of that.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|a) obejmuje wiele towarów, które są dostarczane osobno.
            POLISH|b) obejmuje towar dostarczany regularnie.
            ENGLISH|a) covers many goods that are delivered separately.
            ENGLISH|b) covers goods delivered regularly.
            """
    )
    void readsALabelAfterAnEmptyAttributeAsTheLabelAlone(Language language, String prose) {
        assertEquals(this.rulesOf(prose, language), this.rulesOf("{empty}" + prose, language), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Jeśli pracowałeś(-aś) za granicą, dołącz zaświadczenie.", "Lista kontenera(-ów) jest pusta.",
            "Czy mogłeś(-aś) wykonywać zawód?", "Czy wybrałeś(-łaś) już termin?"
        }
    )
    void leavesAPolishAlternativeEndingToTheConventionCheck(String prose) {
        assertEquals(List.of(), this.rulesOf(prose, Language.POLISH), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "If you worked abroad, attach the certificate(s).", "Remove every container(s) from the list.",
            "Could the reviewer(s) do the work?", "Have the owner(s) already chosen a date?"
        }
    )
    void leavesAnEnglishOptionalEndingToTheConventionCheck(String prose) {
        assertEquals(List.of(), this.rulesOf(prose, Language.ENGLISH), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Jeśli pracowałeś(-aś) za grnicą, dołącz zaświadczenie.", "Lista kontenera(-ów) jest pussta."}
    )
    void raisesAPolishMisspellingBesideAnEnding(String prose) {
        assertTrue(this.rulesOf(prose, Language.POLISH).contains(POLISH_SPELLING), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"If you worked abrod, attach the certificate(s).", "Remove every container(s) from the lisst."}
    )
    void raisesAnEnglishMisspellingBesideAnEnding(String prose) {
        assertTrue(this.rulesOf(prose, Language.ENGLISH).contains(ENGLISH_SPELLING), prose);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|Wyjątek opisuje art. 299 § 1 zd. 2 ustawy.
            ENGLISH|The exception is described in Article 299 paragraph 1 sentence 2 of the act.
            POLISH|Wyjątek opisuje art. 4 § 1 pkt 4 ppkt b ustawy.
            ENGLISH|The exception is described in Article 4 paragraph 1 point 4 subsection (b) of the act.
            POLISH|Wyjątek opisuje art. 4 § 1 lit. a tiret drugie ustawy.
            ENGLISH|The exception is described in Article 4 paragraph 1 letter (a) second indent of the act.
            """
    )
    void acceptsTheCatalogUnitsOnlyBesideTheirDesignations(Language language, String prose) {
        assertFalse(
            this.rulesOf(prose, language).contains(
                language == Language.POLISH ? POLISH_SPELLING : ENGLISH_SPELLING
            ), prose
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|Wyjątek opisuje art. 299 § 1 zd. 2 ustawy o towarrah.
            ENGLISH|The exception is described in Article 299 paragraph 1 sentence 2 of the act on godds.
            POLISH|Wyjątek opisuje art. 4 § 1 pkt 4 ppkt b ustawy o towarrah.
            ENGLISH|The exception is described in Article 4 paragraph 1 point 4 subsection (b) of the act on godds.
            POLISH|Wyjątek opisuje art. 4 § 1 lit. a tiret drugie ustawy o towarrah.
            ENGLISH|The exception is described in Article 4 paragraph 1 letter (a) second indent of the act on godds.
            """
    )
    void keepsMisspellingsBesideRecognizedUnitReferences(Language language, String prose) {
        assertTrue(
            this.rulesOf(prose, language).contains(
                language == Language.POLISH ? POLISH_SPELLING : ENGLISH_SPELLING
            ), prose
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Wyraz zd. opisuje wyjątek.", "Wyraz ppkt opisuje wyjątek."})
    void keepsUnknownLabelsOutsideALegalDesignation(String prose) {
        assertTrue(this.rulesOf(prose, Language.POLISH).contains(POLISH_SPELLING), prose);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            POLISH|Wyjątek opisują art. 14na, art. 119zzk i art. 14k-14nb ustawy.
            ENGLISH|The exception is described in Articles 14na, 119zzk and 14k-14nb of the act.
            POLISH|Artykuł 5b ustawy opisuje wyjątek.
            ENGLISH|Article 5b of the act describes the exception.
            """
    )
    void acceptsSeveralSuffixLettersAndAFullWordLabel(Language language, String prose) {
        assertFalse(
            this.rulesOf(prose, language).contains(
                language == Language.POLISH ? POLISH_SPELLING : ENGLISH_SPELLING
            ), prose
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            Przepis art. 50a. ust. 1 ustawy obowiązuje.|false
            Przepis art. 7. zd. 2 ustawy obowiązuje.|false
            """
    )
    void leavesAStrayPeriodInsideAReferenceToTheReferenceRule(String prose, boolean opening) {
        assertEquals(opening, this.rulesOf(prose, Language.POLISH).contains("UPPERCASE_SENTENCE_START"), prose);
    }

    private List<String> rulesOf(String prose, Language language) {
        return new LanguageToolCheck(this.parsed("= Title\n\n" + prose + "\n", language), NOTHING)
            .raised().stream().map(raised -> raised.rule().name()).toList();
    }

    @SneakyThrows
    private ParsedDocument parsed(String source, Language language) {
        Path input = this.workspace.resolve("README.adoc");
        Files.writeString(input, source);
        ProjectRepository repository = new ProjectRepository(this.workspace);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
