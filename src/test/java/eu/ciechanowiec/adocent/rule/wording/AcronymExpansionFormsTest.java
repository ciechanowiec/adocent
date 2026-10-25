package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Full names with linking words, a trailing head word, an annotated parenthesis or a language label.
 */
class AcronymExpansionFormsTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Apply to the courts and tribunals service (CTS) by post.|CTS",
            "Send the form to HM Courts and Tribunals Service (HMCTS).|HMCTS",
            "Send the form to HM Courts and Tribunals Service ([.abbr]#HMCTS#).|HMCTS",
            "Wyślij wniosek do biura obsługi w urzędzie ([.abbr]#BOU#).|BOU",
            "A patient and public involvement (PPI) group read the findings.|PPI",
            "The table gives the standard error of measurement (SEM).|SEM",
            "Banks report the return on capital employed (ROCE).|ROCE",
            "Investors compare the rate of return (ROR).|ROR",
            "Skontaktuj się z zakładem ubezpieczeń i świadczeń (ZUŚ).|ZUŚ",
            "Wniosek trafia do biura obsługi w urzędzie (BOU).|BOU",
            "Lekarz prowadzi rejestr chorób z zakażeniem (RCZ).|RCZ"
        }
    )
    void recognizesLinkingWordsThatSupplyNoLetter(String wording, String term) {
        assertEquals(Set.of(term), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The team adopted the new rules (NSR).",
            "The table gives the error of measurement (SEM).",
            "Apply to the courts and offices (CTS) by post.",
            "Apply to the courts and offices ([.abbr]#CTS#) by post.",
            "Wyślij wniosek do biura w urzędzie ([.abbr]#BOU#).",
            "The office of the tribunal (OTS) replied.",
            "Zespół przyjął nowe zasady (NSZ).",
            "Wniosek trafia do biura w urzędzie (BOU).",
            "Lekarz prowadzi rejestr z zakażeniem (RCZ)."
        }
    )
    void rejectsLinkingWordsWithoutTheOtherInitials(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Intra-articular corticosteroid injections (IACs) relieve pain.|IACs",
            "The clinic offers cognitive behavioral therapy sessions (CB-T).|CB-T",
            "Measure the gross domestic product growth (GDP) yearly.|GDP",
            "System przechowuje elektroniczną dokumentację medyczną pacjentów (EDM).|EDM",
            "Szpital prowadzi dzienny oddział psychiatrii pacjentów (DOP).|DOP"
        }
    )
    void recognizesOneTrailingWordThatSuppliesNoLetter(String wording, String term) {
        assertEquals(Set.of(term), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The city keeps large old trees in parks (LOT).",
            "Measure the gross domestic product growth rate (GDP) yearly.",
            "The clinic offers corticosteroid injections (IACs).",
            "Miasto chroni duże stare drzewa w parkach (DSD).",
            "Szpital prowadzi dzienny oddział psychiatrii dla pacjentów (DOP)."
        }
    )
    void rejectsMoreThanOneTrailingWordOrAMissingInitial(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Colonies died at 4 degree heating weeks (DHW, units °C-weeks; [18]).|DHW",
            "The team reports gross national income (GNI; see below).|GNI",
            "Grafen powstaje przez osadzanie z fazy gazowej (CVD, z ang. _chemical vapor deposition_).|CVD",
            "Proces wymaga osadzania (CVD, ang. chemical vapor deposition).|CVD",
            "Raport podaje produkt krajowy brutto (PKB, dane roczne).|PKB",
            "The method uses deposition (CVD, chemical vapor deposition) on metals.|CVD"
        }
    )
    void recognizesMoreTextAfterTheAcronymInsideTheParentheses(String wording, String term) {
        assertEquals(Set.of(term), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Colonies died at heat stress (DHW, units °C-weeks; [18]).",
            "The team reports the yearly value (GNI; see below).",
            "Proces wymaga osadzania (CVD, z ang. physical vapor deposition).",
            "Raport podaje wartość roczną (PKB, dane roczne).",
            "The method uses deposition (CVD units, chemical vapor deposition) on metals."
        }
    )
    void rejectsMoreTextInsideTheParenthesesThatSpellsNothing(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Firma nazwała produkt HSMG (ang. High Strength Metallurgical Graphene).|HSMG",
            "Firma stosuje metodę CVD (z ang. chemical vapor deposition) na metalach.|CVD",
            "Lekarz rozpoznał LES (łac. lupus erythematosus systemicus).|LES",
            "The company named it HSMG (English High Strength Metallurgical Graphene).|HSMG"
        }
    )
    void recognizesAReversedFullNameAfterALanguageLabel(String wording, String term) {
        assertEquals(Set.of(term), AcronymExpansions.in(wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Firma nazwała produkt HSMG (ang. High Strength Graphene).",
            "Firma stosuje metodę CVD (z ang. physical vapor deposition) na metalach.",
            "Firma nazwała produkt HSMG (niem. High Strength Metallurgical Graphene).",
            "The company named it HSMG (English Strength Metallurgical Graphene)."
        }
    )
    void rejectsALabelledFullNameThatDoesNotSpellTheAcronym(String wording) {
        assertEquals(Set.of(), AcronymExpansions.in(wording));
    }
}
