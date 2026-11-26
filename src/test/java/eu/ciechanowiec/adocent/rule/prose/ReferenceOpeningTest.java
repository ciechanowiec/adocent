package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the reference opening check tells a paragraph that points back at an earlier paragraph from a
 * paragraph that names its own concept.
 *
 * <p>Each language carries the same scenarios. Reported paragraphs open with a personal pronoun, a
 * possessive, a lead-in followed by a pronoun, a quantifier followed by a pronoun, a shorthand, a
 * demonstrative followed by a noun or a verb, a lead-in followed by a shorthand or a demonstrative,
 * and a pro-form. A reference is reported as the first paragraph of the document, in italics, as a
 * numbered paragraph, as a paragraph attached by a list continuation, as an unordered list item, as an
 * admonition, inside an example block, and as a demonstrative in the second paragraph of a section.
 * Accepted paragraphs hold the reference inside the paragraph, in lowercase as a genuine-list item, in
 * a table cell, inside a quotation, after a parenthesis, in a block title, a verse, a quote block and a
 * listing. A demonstrative is accepted before a noun naming the document, an agreement or a year, in
 * a paragraph ending with a colon, in a paragraph or a numbered paragraph written directly under a
 * heading, also past an anchor and an attribute list, or at the start of the document, before a word
 * repeated from the paragraph before, and opening a free relative clause. Longer words that only begin with a listed
 * one, and words listed only for
 * the other language, are accepted. The English contraction it's, the complementizer in to ensure
 * that, a hyphenated such-and-such and an opening the empty lead-in check reports, and the Polish
 * free relative to, co, the correlative im więcej and the adverbs tak, teraz and tymczasem, are the
 * native cases of each language.
 */
class ReferenceOpeningTest {

    private static final String IT = "It";

    private static final String ONA = "Ona";

    private static final String THIS = "This";

    private static final String TA = "Ta";

    @TempDir
    private Path root;

    @ParameterizedTest
    @MethodSource("englishReferences")
    void reportsTheEnglishReference(String body, int line, int column, String words) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, words);
    }

    @ParameterizedTest
    @MethodSource("polishReferences")
    void reportsThePolishReference(String body, int line, int column, String words) {
        List<Finding> found = new LanguageText(this.root, Language.POLISH).checked(new ReferenceOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, words);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The tenant pays a deposit. It is returned when the agreement ends.",
            "The fee covers:\n\n. the hall,\n. its kitchen.",
            "|===\n|Option |Note\n\n|Card\n|It works above EUR 10\n|===",
            "The landlord says:\n\n\"`They are returned in May.`\"",
            "The fee covers the hall.\n\n(It also covers the kitchen.)",
            ".They Are Returned\nThe deposit is returned in May.",
            "[verse]\n____\nThey came at night.\n____",
            "[quote]\n____\nThey are returned in May.\n____",
            "----\nThey are returned in May.\n----",
            "The fees follow.\n\nThis section lists the fees.",
            "The parties sign below.\n\nThis agreement ends in May.",
            "The fee was EUR 10.\n\nThis year the fee is EUR 12.",
            "The tool reads two formats.\n\nThese are the supported formats:\n\n* PDF\n* DOCX",
            "These rules describe the tool.",
            "== Security\n\nThese rules govern access.",
            "== Fees\n\n. These rules set the fees.\n. The tenant pays monthly.",
            "[[fees]]\n== Fees\n\n[#intro]\nThese rules set the fees.",
            "The tenant pays a rental deposit and monthly rent.\n\nThis rental deposit covers unpaid rent.",
            "The fee is EUR 10.\n\nThose who pay early get a discount.",
            "The fee is EUR 10.\n\nItem prices include tax.\n\nThesis statements open the essay.",
            "The fee is EUR 10.\n\nTheme colors follow the brand.\n\nShelter costs extra.",
            "The fee is EUR 10.\n\nTen guests booked the hall.\n\nOne guest left early.",
            "The bank checks the account.\n\nTo ensure that the fee is paid, the bank sends a reminder.",
            "The lease is short.\n\nSuch-and-such clauses are void.",
            "The deposit is refundable.\n\nIt is important to note that the rent is not."
        }
    )
    void leavesOtherEnglishParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body), body
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Najemca wpłaca kaucję. Ona jest zwracana po zakończeniu umowy.",
            "Opłata obejmuje:\n\n. salę,\n. jej kuchnię.",
            "|===\n|Opcja |Uwaga\n\n|Karta\n|Ona działa powyżej 10 zł\n|===",
            "Wynajmujący mówi:\n\n\"`Oni zwracają kaucję w maju.`\"",
            "Opłata obejmuje salę.\n\n(Ona obejmuje też kuchnię.)",
            ".Oni zwracają kaucję\nKaucja jest zwracana w maju.",
            "[verse]\n____\nOni przyszli nocą.\n____",
            "[quote]\n____\nOni zwracają kaucję w maju.\n____",
            "----\nOni zwracają kaucję w maju.\n----",
            "Opłaty są poniżej.\n\nTa sekcja opisuje opłaty.",
            "Strony podpisują poniżej.\n\nTa umowa wygasa w maju.",
            "Opłata wynosiła 10 zł.\n\nW tym roku opłata wynosi 12 zł.",
            "Narzędzie czyta dwa formaty.\n\nTe formaty są obsługiwane:\n\n* PDF\n* DOCX",
            "Te zasady opisują narzędzie.",
            "== Bezpieczeństwo\n\nTe zasady regulują dostęp.",
            "== Opłaty\n\n. Te zasady ustalają opłaty.\n. Najemca płaci co miesiąc.",
            "[[oplaty]]\n== Opłaty\n\n[#wstep]\nTe zasady ustalają opłaty.",
            "Najemca wpłaca kaucję najmu i miesięczny czynsz.\n\nTa kaucja pokrywa zaległy czynsz.",
            "Opłata wynosi 10 zł.\n\nCi, którzy płacą wcześniej, dostają rabat.",
            "Opłata wynosi 10 zł.\n\nOnomatopeja naśladuje dźwięk.\n\nTęcza pojawia się po deszczu.",
            "Opłata wynosi 10 zł.\n\nIchtiolog bada ryby.\n\nTamtejszy rynek jest mały.",
            "Opłata wynosi 10 zł.\n\nThey to angielskie słowo.\n\nIts również nim jest.",
            "Umowa jest krótka.\n\nTo, co zapisano w umowie, wiąże strony.",
            "Opłata rośnie z liczbą gości.\n\nIm więcej osób, tym wyższa opłata.",
            "Umowa jest krótka.\n\nTak zapisana umowa wiąże.\n\nTeraz najemca płaci.\n\nTymczasem sala stoi pusta."
        }
    )
    void leavesOtherPolishParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new ReferenceOpening(), body), body
        );
    }

    private static Stream<Arguments> englishReferences() {
        return Stream.of(
            Arguments.of(
                "The tenant pays a rental deposit and monthly rent.\n\nThey are due on the first day of the month.",
                5, 1, "They"
            ),
            Arguments.of("The tenant pays a deposit.\n\nIt is returned when the agreement ends.", 5, 1, IT),
            Arguments.of("The tenant pays a deposit.\n\nIt's returned within 30 days.", 5, 1, IT),
            Arguments.of("The landlord signs the lease.\n\nHis signature closes the lease.", 5, 1, "His"),
            Arguments.of(
                "The report lists the fees and the taxes.\n\nTo make them comparable, the report rounds every amount.",
                5, 1, "To make them"
            ),
            Arguments.of(
                "The landlord sends a receipt.\n\nWhen it arrives, the tenant signs the form.", 5, 1, "When it"
            ),
            Arguments.of("The tenant and the landlord meet.\n\nEach of them signs the form.", 5, 1, "Each of them"),
            Arguments.of("The lease names a penalty.\n\nSuch a clause is void.", 5, 1, "Such"),
            Arguments.of("The deposit is refundable.\n\nThe same applies to the rent.", 5, 1, "The same"),
            Arguments.of("The fee is due on Monday.\n\nThe above applies to every tenant.", 5, 1, "The above"),
            Arguments.of("The tenant pays a deposit and monthly rent.\n\nThis amount is returned in May.", 5, 1, THIS),
            Arguments.of("The landlord keeps the deposit.\n\nThis means the tenant pays twice.", 5, 1, THIS),
            Arguments.of("The court can void a clause.\n\nIn such cases, the lease continues.", 5, 1, "In such"),
            Arguments.of("The fee rises.\n\nFor this reason, the tenant moves.", 5, 1, "For this"),
            Arguments.of("The tenant can change the address.\n\nTo do so, open the settings.", 5, 1, "To do so"),
            Arguments.of("They are due on Monday.", 3, 1, "They"),
            Arguments.of("The tenant pays a deposit.\n\n_It_ is returned in May.", 5, 2, IT),
            Arguments.of(". The tenant pays a deposit.\n. It is returned in May.", 4, 3, IT),
            Arguments.of(
                ". The tenant pays a deposit.\n+\nIt is returned in May.\n. The landlord signs the receipt.", 5, 1, IT
            ),
            Arguments.of("* The tenant pays a deposit.\n* It is returned in May.", 4, 3, IT),
            Arguments.of("The tenant pays a deposit.\n\nNOTE: It is returned in May.", 5, 7, IT),
            Arguments.of("The tenant pays a deposit.\n\n====\nIt is returned in May.\n====", 6, 1, IT),
            Arguments.of("== Fees\n\nThe tenant pays a deposit.\n\nThis amount is returned in May.", 7, 1, THIS)
        );
    }

    private static Stream<Arguments> polishReferences() {
        return Stream.of(
            Arguments.of(
                "Najemca wpłaca kaucję najmu i miesięczny czynsz.\n\nOne są płatne pierwszego dnia miesiąca.",
                5, 1, "One"
            ),
            Arguments.of("Najemca wpłaca kaucję.\n\nOna jest zwracana po zakończeniu umowy.", 5, 1, ONA),
            Arguments.of("Najemca płaci z góry.\n\nDzięki temu najemca oszczędza.", 5, 1, "Dzięki temu"),
            Arguments.of("Wynajmujący podpisuje umowę.\n\nJego podpis zamyka umowę.", 5, 1, "Jego"),
            Arguments.of(
                "Raport wymienia opłaty i podatki.\n\nAby je porównać, raport zaokrągla każdą kwotę.", 5, 1, "Aby je"
            ),
            Arguments.of(
                "Wynajmujący wysyła pokwitowanie.\n\nGdy ono dotrze, najemca podpisuje formularz.", 5, 1, "Gdy ono"
            ),
            Arguments.of(
                "Najemca i wynajmujący spotykają się.\n\nKażdy z nich podpisuje formularz.", 5, 1, "Każdy z nich"
            ),
            Arguments.of("Umowa przewiduje karę.\n\nTaka klauzula jest nieważna.", 5, 1, "Taka"),
            Arguments.of("Kaucja jest zwrotna.\n\nTa sama zasada dotyczy czynszu.", 5, 1, "Ta sama"),
            Arguments.of(
                "Opłata jest należna w poniedziałek.\n\nPowyższa zasada dotyczy każdego najemcy.", 5, 1, "Powyższa"
            ),
            Arguments.of(
                "Najemca wpłaca kaucję najmu i miesięczny czynsz.\n\nTa kwota jest zwracana po zakończeniu umowy.",
                5, 1, TA
            ),
            Arguments.of("Wynajmujący zatrzymuje kaucję.\n\nTo oznacza, że najemca płaci dwa razy.", 5, 1, "To"),
            Arguments.of("Sąd może unieważnić klauzulę.\n\nW takim przypadku umowa obowiązuje dalej.", 5, 1, "W takim"),
            Arguments.of("Opłata rośnie.\n\nZ tego powodu najemca się wyprowadza.", 5, 1, "Z tego"),
            Arguments.of("Najemca może zmienić adres.\n\nAby to zrobić, otwórz ustawienia.", 5, 1, "Aby to"),
            Arguments.of("Oni płacą w poniedziałek.", 3, 1, "Oni"),
            Arguments.of("Najemca wpłaca kaucję.\n\n_Ona_ jest zwracana w maju.", 5, 2, ONA),
            Arguments.of(". Najemca wpłaca kaucję.\n. Ona jest zwracana w maju.", 4, 3, ONA),
            Arguments.of(
                ". Najemca wpłaca kaucję.\n+\nOna jest zwracana w maju.\n. Wynajmujący podpisuje pokwitowanie.", 5, 1,
                ONA
            ),
            Arguments.of("* Najemca wpłaca kaucję.\n* Ona jest zwracana w maju.", 4, 3, ONA),
            Arguments.of("Najemca wpłaca kaucję.\n\nNOTE: Ona jest zwracana w maju.", 5, 7, ONA),
            Arguments.of("Najemca wpłaca kaucję.\n\n====\nOna jest zwracana w maju.\n====", 6, 1, ONA),
            Arguments.of("== Opłaty\n\nNajemca wpłaca kaucję.\n\nTa kwota jest zwracana w maju.", 7, 1, TA)
        );
    }

    private static void assertPlace(Finding finding, int line, int column, String words) {
        assertEquals(line, finding.span().startLine(), words);
        assertEquals(column, finding.span().startColumn(), words);
        assertEquals(column + words.length() - 1, finding.span().endColumn(), words);
    }
}
