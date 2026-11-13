package eu.ciechanowiec.adocent.notation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.regex.MatchResult;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * An authority's file mark is read whole, and numbers that only resemble one stay ordinary text.
 */
class AdministrativeReferencesTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            Decyzja DKN.5131.17.2024 nakłada karę.|DKN.5131.17.2024
            The ruling 0113-KDIPT2-1.4011.833.2020.2.AP concerns tax.|0113-KDIPT2-1.4011.833.2020.2.AP
            Pismo V.565.75.2017.GH wysłano.|V.565.75.2017.GH
            Sprawa ZPB-II.4041.3.2021 trwa.|ZPB-II.4041.3.2021
            Interpretacja 0115-KDIT3.4011.152.2019.2.DP, wydana później.|0115-KDIT3.4011.152.2019.2.DP
            Decyzja nr SO.(...).2.319.2020.|SO.(...).2.319.2020
            (sprawa o sygn. DKN.5131.17.2024.(...)).|DKN.5131.17.2024.(...)
            Pismo ma znak V.565.75.2017.GH.footnote:data[strona 1].|V.565.75.2017.GH
            """
    )
    void readsACompleteFileMark(String text, String mark) {
        List<MatchResult> found = new AdministrativeReferences(text).matches();
        assertEquals(List.of(mark), found.stream().map(MatchResult::group).toList(), text);
        int start = text.indexOf(mark);
        assertTrue(new AdministrativeReferences(text).contains(start, start + mark.length()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Adres 192.168.1.2020 jest lokalny.", "Wersja v1.2.3.2020 działa.", "Termin 12.03.2020 minął.",
            "Znak dkn.5131.17.2024 jest pisany małymi literami.", "Znak DKN.51310.17.2024 ma za długi symbol.",
            "Znak DKN.5131.17.2124 podaje rok spoza zakresu.", "Znak DKN.5131.17.2024x ma dopisaną literę.",
            "Znak DKN.5131.2024 nie ma numeru sprawy.", "The file DKN-5131-17-2024 uses hyphens."
        }
    )
    void leavesNumbersThatOnlyResembleAFileMark(String text) {
        assertEquals(List.of(), new AdministrativeReferences(text).matches(), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Decyzja DKN.5131.17.2024 nakłada karę.", "The decision DKN.5131.17.2024 is final."})
    void holdsNoWordBesideTheMark(String text) {
        int after = text.indexOf("2024") + "2024".length() + 1;
        assertFalse(new AdministrativeReferences(text).contains(after, after + 1), text);
    }
}
