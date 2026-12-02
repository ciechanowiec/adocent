package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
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
 *
 * <p>Comparative words carry their own shared scenarios. A comparative word is reported on its own, as
 * a plural, after a lead-in, at the start of the document, and where a demonstrative would be accepted:
 * directly under a heading, in a paragraph ending with a colon and before a word repeated from the
 * paragraph before. A comparative word is accepted followed by what it is compared with, before a noun
 * naming the document, directly or through the words naming a part of it, as the contrastive connective on the other
 * hand or z drugiej strony, inside the
 * paragraph, and as the start of a longer word. The English in other words and the Polish innymi słowy
 * are left to the empty lead-in check. The Polish verb forms pozostało, pozostała and pozostali, which
 * the check does not tell from adjectives, are the native boundary of Polish.
 *
 * <p>Words standing in for an earlier event or place carry their own shared scenarios. Such a word is
 * reported on its own and before a comma, after a lead-in, at the start of the document, directly
 * under a heading, in a paragraph ending with a colon, as an admonition and inside an example block.
 * Later and później are reported before a word pointing back at a day. Such a word is accepted inside
 * the paragraph, opening a numbered step, an unordered list item or a paragraph attached by a list
 * continuation, in lowercase as a genuine-list item, followed by what it is compared with, before a
 * period of time that is the present one, as a correlative or contrastive phrase, as the start of a
 * longer word or an adjective, and as the adversative meanwhile or tymczasem and the deictic now or
 * teraz. The shorthands the foregoing, the above-named, ww., w/w and rzeczony are reported. The
 * existential there, also before a negative contraction, and the variant afterward are the native cases of English, and
 * wówczas, stamtąd,
 * a relative clause after wtedy and the correlatives wtedy, gdy, wówczas, gdy and tam, gdzie are the
 * native cases of Polish.
 */
class ReferenceOpeningTest {

    private static final String IT = "It";

    private static final String ONA = "Ona";

    private static final String THIS = "This";

    private static final String TA = "Ta";

    private static final String OTHER = "Other";

    private static final String INNE = "Inne";

    private static final String THEN = "Then";

    private static final String LATER = "Later";

    private static final String POTEM = "Potem";

    private static final String POZNIEJ = "Później";

    private static final int RIGHT_SINGLE_QUOTATION_MARK = 0x2019;

    @TempDir
    private Path root;

    @ParameterizedTest
    @MethodSource({"englishReferences", "englishComparatives", "englishSequences"})
    void reportsTheEnglishReference(String body, int line, int column, String words) {
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body);
        assertEquals(1, found.size(), body);
        assertPlace(found.getFirst(), line, column, words);
    }

    @ParameterizedTest
    @MethodSource({"polishReferences", "polishComparatives", "polishSequences"})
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

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The tenant pays rent.\n\nOther than the deposit, the tenant pays nothing in advance.",
            "The landlord keeps the deposit.\n\nOn the other hand, the tenant keeps the keys.",
            "The fees follow.\n\nOther sections describe the taxes.",
            "The fees follow.\n\nIn the rest of this manual, a fee is a monthly amount.",
            "The fees follow.\n\nThe remainder of the guide lists the taxes.",
            "The deposit is refundable.\n\nIn other words, the tenant gets the deposit back.",
            "The landlord signs the lease.\n\nSimilarly to the landlord, the tenant signs the receipt.",
            "The tenant and the landlord meet.\n\nThe tenant signs first. The other party signs later.",
            "The fee is EUR 10.\n\nOtherness is a theme of the essay.\n\nThe restaurant opens at noon.",
            "The fee is EUR 10.\n\nSimilarity scores rank the results.\n\nRemainders are rounded."
        }
    )
    void leavesEnglishComparativeParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body), body
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Najemca płaci czynsz.\n\nInne niż gotówka formy płatności wymagają zgody.",
            "Wynajmujący zatrzymuje kaucję.\n\nZ drugiej strony najemca zatrzymuje klucze.",
            "Opłaty są poniżej.\n\nPozostałe rozdziały opisują podatki.",
            "Opłaty są poniżej.\n\nW pozostałej części tego podręcznika opłata oznacza kwotę miesięczną.",
            "Opłaty są poniżej.\n\nReszta tego rozdziału wymienia podatki.",
            "Kaucja jest zwrotna.\n\nInnymi słowy, najemca odzyskuje kaucję.",
            "Wynajmujący podpisuje umowę.\n\nPodobnie jak wynajmujący, najemca podpisuje pokwitowanie.",
            "Wynajmujący podpisuje umowę.\n\nTak samo jak wynajmujący, najemca podpisuje pokwitowanie.",
            "Najemca i wynajmujący spotykają się.\n\nNajemca podpisuje pierwszy. Inna strona podpisuje później.",
            "Opłata wynosi 10 zł.\n\nInnowacja obniża koszty.\n\nPozostałość po remoncie zajmuje piwnicę.",
            "Termin mija w maju.\n\nPozostało pięć dni.\n\nPozostała jedna osoba.\n\nPozostali goście wyszli."
        }
    )
    void leavesPolishComparativeParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.POLISH).checked(new ReferenceOpening(), body), body
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The landlord inspects the flat. Then the tenant returns the keys.",
            "To renew the lease:\n\n. Sign the form.\n. Then send the form to the landlord.",
            "* The landlord inspects the flat.\n* Then the tenant returns the keys.",
            ". The landlord inspects the flat.\n+\nThen the tenant returns the keys.\n. The landlord signs.",
            "The fee covers:\n\n. the hall,\n. then the kitchen.",
            "The landlord inspects the flat.\n\nWhen the inspection ends, the tenant returns the keys.",
            "The landlord inspects the flat.\n\nThere is a fee for cleaning.",
            "The landlord inspects the flat.\n\nThere are two keys to return.",
            "The landlord inspects the flat.\n\nThere's a fee for cleaning.",
            "The landlord inspects the flat.\n\nIf there is damage, the tenant pays for the repair.",
            "The landlord inspects the flat.\n\nThere hasn't been a fee for cleaning.",
            "The landlord inspects the flat.\n\nThere couldn't be a fee for cleaning.",
            "The landlord inspects the flat.\n\nThere cannot be a fee for cleaning.",
            "The app shows the rent.\n\nLater versions add a calendar.",
            "The fee is EUR 10.\n\nLater this year, the fee rises to EUR 12.",
            "The fee is EUR 10.\n\nLater than May, the fee doubles.",
            "The tenant may stay until May.\n\nThen again, the tenant may leave early.",
            "The tenant pays a deposit.\n\nMeanwhile the hall stands empty.\n\nNow the tenant pays the rent.",
            "The fee rises.\n\nTherefore the tenant moves.\n\nTherapy costs extra.\n\nLateral walls are thin."
        }
    )
    void leavesEnglishSequenceParagraphsAlone(String body) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body), body
        );
    }

    /*
     * A typographic apostrophe, written by its code point because the sources carry no escaped or
     * typographic characters.
     */
    @Test
    void leavesTheExistentialThereBeforeATypographicApostropheAlone() {
        String body = "The landlord inspects the flat.\n\nThere isn" + Character.toString(RIGHT_SINGLE_QUOTATION_MARK)
            + "t a fee for cleaning.";
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(new ReferenceOpening(), body), body
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Wynajmujący ogląda mieszkanie. Potem najemca zwraca klucze.",
            "Aby przedłużyć umowę:\n\n. Podpisz formularz.\n. Następnie wyślij formularz wynajmującemu.",
            "* Wynajmujący ogląda mieszkanie.\n* Potem najemca zwraca klucze.",
            ". Wynajmujący ogląda mieszkanie.\n+\nPotem najemca zwraca klucze.\n. Wynajmujący podpisuje pokwitowanie.",
            "Opłata obejmuje:\n\n. salę,\n. potem kuchnię.",
            "Wynajmujący ogląda mieszkanie.\n\nPo oględzinach najemca zwraca klucze.",
            "Wynajmujący ogląda mieszkanie.\n\nWtedy, gdy najemca wyjeżdża, wynajmujący zabiera klucze.",
            "Wynajmujący ogląda mieszkanie.\n\nWówczas, gdy brakuje kluczy, najemca płaci karę.",
            "Wynajmujący ogląda mieszkanie.\n\nTam, gdzie stoi szafa, jest gniazdko.",
            "Wynajmujący ogląda mieszkanie.\n\nGdy brakuje kluczy, najemca płaci karę.",
            "Aplikacja pokazuje czynsz.\n\nPóźniejsze wersje dodają kalendarz.",
            "Opłata wynosi 10 zł.\n\nPóźniej w tym roku opłata wzrośnie do 12 zł.",
            "Opłata wynosi 10 zł.\n\nPóźniej niż w maju opłata się podwaja.",
            "Najemca może zostać do maja.\n\nZ drugiej strony najemca może wyjechać wcześniej.",
            "Najemca wpłaca kaucję.\n\nTymczasem sala stoi pusta.\n\nTeraz najemca płaci czynsz.",
            "Opłata rośnie.\n\nNastępny najemca płaci więcej.\n\nTamburyn gra.\n\nPotemkinowska fasada kryje ruinę."
        }
    )
    void leavesPolishSequenceParagraphsAlone(String body) {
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

    private static Stream<Arguments> englishComparatives() {
        return Stream.of(
            Arguments.of(
                "The library keeps the original image.\n\nOther versions of media files are made on upload.", 5, 1,
                OTHER
            ),
            Arguments.of("The tenant pays by transfer.\n\nAnother option is a card.", 5, 1, "Another"),
            Arguments.of("Two tenants pay on Monday.\n\nThe others pay on Friday.", 5, 1, "The others"),
            Arguments.of("The bank keeps EUR 10 of the deposit.\n\nThe rest is refunded in May.", 5, 1, "The rest"),
            Arguments.of("The bank keeps a fee.\n\nThe rest of the deposit is refunded.", 5, 1, "The rest"),
            Arguments.of("The bank keeps a fee.\n\nThe remainder is refunded in May.", 5, 1, "The remainder"),
            Arguments.of("The tool converts the first file.\n\nRemaining files are skipped.", 5, 1, "Remaining"),
            Arguments.of("The card must be valid.\n\nOtherwise, the bank declines the payment.", 5, 1, "Otherwise"),
            Arguments.of(
                "The landlord signs the lease.\n\nSimilarly, the tenant signs the receipt.", 5, 1, "Similarly"
            ),
            Arguments.of("The landlord signs the lease.\n\nLikewise, the tenant signs the receipt.", 5, 1, "Likewise"),
            Arguments.of("The court voids one clause.\n\nIn other cases, the lease continues.", 5, 1, "In other"),
            Arguments.of("Other tenants pay on Friday.", 3, 1, OTHER),
            Arguments.of("== Media\n\nOther versions are made on upload.", 5, 1, OTHER),
            Arguments.of("The tool reads PDF.\n\nOther formats are listed below:\n\n* DOCX", 5, 1, OTHER),
            Arguments.of("The tenant pays a deposit.\n\nOther deposits are paid by the landlord.", 5, 1, OTHER)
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

    private static Stream<Arguments> polishComparatives() {
        return Stream.of(
            Arguments.of(
                "Biblioteka przechowuje oryginał.\n\nInne wersje plików multimedialnych powstają przy przesłaniu.",
                5, 1, INNE
            ),
            Arguments.of("Najemca płaci przelewem.\n\nInna możliwość to karta.", 5, 1, "Inna"),
            Arguments.of("Dwóch najemców płaci w poniedziałek.\n\nInni najemcy płacą w piątek.", 5, 1, "Inni"),
            Arguments.of("Bank zatrzymuje 10 zł kaucji.\n\nReszta jest zwracana w maju.", 5, 1, "Reszta"),
            Arguments.of("Bank zatrzymuje opłatę.\n\nReszta tej kaucji jest zwracana.", 5, 1, "Reszta"),
            Arguments.of("Bank zatrzymuje opłatę.\n\nPozostałą kwotę bank zwraca w maju.", 5, 1, "Pozostałą"),
            Arguments.of("Narzędzie konwertuje pierwszy plik.\n\nPozostałe pliki są pomijane.", 5, 1, "Pozostałe"),
            Arguments.of(
                "Karta musi być ważna.\n\nW przeciwnym razie bank odrzuca płatność.", 5, 1, "W przeciwnym razie"
            ),
            Arguments.of("Wynajmujący podpisuje umowę.\n\nPodobnie najemca podpisuje pokwitowanie.", 5, 1, "Podobnie"),
            Arguments.of("Wynajmujący podpisuje umowę.\n\nTak samo najemca podpisuje pokwitowanie.", 5, 1, "Tak samo"),
            Arguments.of(
                "Sąd unieważnia jedną klauzulę.\n\nW innych przypadkach umowa obowiązuje dalej.", 5, 1, "W innych"
            ),
            Arguments.of("Inni najemcy płacą w piątek.", 3, 1, "Inni"),
            Arguments.of("== Multimedia\n\nInne wersje powstają przy przesłaniu.", 5, 1, INNE),
            Arguments.of("Narzędzie czyta PDF.\n\nInne formaty są wymienione poniżej:\n\n* DOCX", 5, 1, INNE),
            Arguments.of("Najemca wpłaca kaucję.\n\nInne kaucje wpłaca wynajmujący.", 5, 1, INNE)
        );
    }

    private static Stream<Arguments> englishSequences() {
        String before = "The landlord inspects the flat.\n\n";
        return Stream.of(
            Arguments.of(before + "Then the tenant returns the keys.", 5, 1, THEN),
            Arguments.of(before + "Afterwards, the tenant returns the keys.", 5, 1, "Afterwards"),
            Arguments.of(before + "Afterward the tenant returns the keys.", 5, 1, "Afterward"),
            Arguments.of(before + "Subsequently, the tenant returns the keys.", 5, 1, "Subsequently"),
            Arguments.of(before + "Thereafter, the tenant returns the keys.", 5, 1, "Thereafter"),
            Arguments.of(before + "Later, the tenant returns the keys.", 5, 1, LATER),
            Arguments.of(before + "Later the tenant returns the keys.", 5, 1, LATER),
            Arguments.of(before + "Later that day, the tenant returns the keys.", 5, 1, LATER),
            Arguments.of("The tenant parks in the courtyard.\n\nThere the tenant also keeps a bike.", 5, 1, "There"),
            Arguments.of("The tenant parks in the courtyard.\n\nThere, the tenant also keeps a bike.", 5, 1, "There"),
            Arguments.of("The tenant parks in the courtyard.\n\nThere bikes stand in a rack.", 5, 1, "There"),
            Arguments.of(
                ". The landlord inspects the flat.\n\n== Keys\n\nThen the tenant returns the keys.", 7, 1, THEN
            ),
            Arguments.of(before + "Until then, the tenant keeps the keys.", 5, 1, "Until then"),
            Arguments.of(before + "Since then, the rent has stayed the same.", 5, 1, "Since then"),
            Arguments.of("The tenant drives to the office.\n\nFrom there, the tenant walks home.", 5, 1, "From there"),
            Arguments.of("Then the tenant returns the keys.", 3, 1, THEN),
            Arguments.of(before + "== Keys\n\nThen the tenant returns the keys.", 7, 1, THEN),
            Arguments.of(before + "Then the tenant signs the following:\n\n* the receipt", 5, 1, THEN),
            Arguments.of(before + "NOTE: Then the tenant returns the keys.", 5, 7, THEN),
            Arguments.of(before + "====\nThen the tenant returns the keys.\n====", 6, 1, THEN),
            Arguments.of("The lease names a penalty.\n\nThe foregoing applies to every tenant.", 5, 1, "The foregoing"),
            Arguments.of(
                "The lease names a landlord.\n\nThe above-named landlord signs the receipt.", 5, 1, "The above-named"
            )
        );
    }

    private static Stream<Arguments> polishSequences() {
        String before = "Wynajmujący ogląda mieszkanie.\n\n";
        return Stream.of(
            Arguments.of(before + "Potem najemca zwraca klucze.", 5, 1, POTEM),
            Arguments.of(before + "Następnie najemca zwraca klucze.", 5, 1, "Następnie"),
            Arguments.of(before + "Wtedy najemca zwraca klucze.", 5, 1, "Wtedy"),
            Arguments.of(before + "Wówczas najemca zwraca klucze.", 5, 1, "Wówczas"),
            Arguments.of(before + "Wtedy najemca, który wyjeżdża, zwraca klucze.", 5, 1, "Wtedy"),
            Arguments.of(before + "Później najemca zwraca klucze.", 5, 1, POZNIEJ),
            Arguments.of(before + "Później, po południu, najemca zwraca klucze.", 5, 1, POZNIEJ),
            Arguments.of(before + "Później tego dnia najemca zwraca klucze.", 5, 1, POZNIEJ),
            Arguments.of("Najemca parkuje na podwórzu.\n\nTam najemca trzyma też rower.", 5, 1, "Tam"),
            Arguments.of("Najemca parkuje na podwórzu.\n\nStamtąd najemca idzie do biura.", 5, 1, "Stamtąd"),
            Arguments.of("Najemca parkuje na podwórzu.\n\nTam rowery stoją w stojaku.", 5, 1, "Tam"),
            Arguments.of(
                ". Wynajmujący ogląda mieszkanie.\n\n== Klucze\n\nPotem najemca zwraca klucze.", 7, 1, POTEM
            ),
            Arguments.of(before + "Jeśli potem brakuje kluczy, najemca płaci karę.", 5, 1, "Jeśli potem"),
            Arguments.of(before + "Gdy wtedy brakuje kluczy, najemca płaci karę.", 5, 1, "Gdy wtedy"),
            Arguments.of("Najemca jedzie do biura.\n\nGdy tam dotrze, najemca dzwoni do domu.", 5, 1, "Gdy tam"),
            Arguments.of("Potem najemca zwraca klucze.", 3, 1, POTEM),
            Arguments.of(before + "== Klucze\n\nPotem najemca zwraca klucze.", 7, 1, POTEM),
            Arguments.of(before + "Potem najemca podpisuje następujące dokumenty:\n\n* pokwitowanie", 5, 1, POTEM),
            Arguments.of(before + "NOTE: Potem najemca zwraca klucze.", 5, 7, POTEM),
            Arguments.of(before + "====\nPotem najemca zwraca klucze.\n====", 6, 1, POTEM),
            Arguments.of("Umowa przewiduje karę.\n\nWw. kara dotyczy każdego najemcy.", 5, 1, "Ww."),
            Arguments.of("Umowa przewiduje karę.\n\nW/w kara dotyczy każdego najemcy.", 5, 1, "W/w"),
            Arguments.of("Umowa przewiduje karę.\n\nRzeczona kara dotyczy każdego najemcy.", 5, 1, "Rzeczona")
        );
    }

    private static void assertPlace(Finding finding, int line, int column, String words) {
        assertEquals(line, finding.span().startLine(), words);
        assertEquals(column, finding.span().startColumn(), words);
        assertEquals(column + words.length() - 1, finding.span().endColumn(), words);
    }
}
