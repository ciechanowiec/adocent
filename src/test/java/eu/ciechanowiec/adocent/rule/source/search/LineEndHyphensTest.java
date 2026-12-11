package eu.ciechanowiec.adocent.rule.source.search;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A word divided by a hyphen at the end of a line reads whole, and every other hyphen near a line end
 * reads as it was written.
 *
 * <p>The texts are written with {@code |} for the line feed a page or a recognized picture ends each
 * line with, and with {@code ~} for the form feed a page ends with.
 */
class LineEndHyphensTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '=', textBlock = """
            The board regu-|lates the gate.=The board regulates the gate.
            Administrator przetwa-|rza dane osobowe.=Administrator przetwarza dane osobowe.
            Komisja przed-|stawia raport roczny.=Komisja przedstawia raport roczny.
            a pre-|cise and com-|plete record=a precise and complete record
            zakres przed-|miotowy i pod-|miotowy=zakres przedmiotowy i podmiotowy
            """
    )
    void joinsAWordDividedAtTheEndOfALine(String written, String read) {
        assertEquals(text(read), LineEndHyphens.joined(text(written)));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '=', textBlock = """
            dane społeczno-|-gospodarcze=dane społeczno-gospodarcze
            a socio-|-economic survey=a socio-economic survey
            """
    )
    void keepsOneHyphenOfACompoundWhoseNextLineRepeatsIt(String written, String read) {
        assertEquals(text(read), LineEndHyphens.joined(text(written)));
    }

    /*
     * The soft hyphen and the Unicode hyphen are built from their code points, since a source file writes
     * no escape for them.
     */
    @ParameterizedTest
    @ValueSource(ints = {0x00AD, 0x2010})
    void joinsAWordDividedByASoftHyphenOrAUnicodeHyphen(int hyphen) {
        String mark = Character.toString(hyphen);
        assertEquals(
            "The board regulates the gate.", LineEndHyphens.joined("The board regu" + mark + "\nlates the gate.")
        );
        assertEquals(
            "Komisja przedstawia raport.", LineEndHyphens.joined("Komisja przed" + mark + "\nstawia raport.")
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "in the years 2014-|2020", "w latach 2014-|2020", "The board regu-~lates the gate.",
            "Komisja przed-~stawia raport.", "an e-mail|reply", "wiadomość e-mail|zwrotna", "the gate -|open",
            "brama -|otwarta", "The gate is open-", "Brama jest otwarta-", "the code A-|7", "kod A-|7",
            "pre-|and post-war rates", "short-|or long-term leases", "neither pre-|nor post-war",
            "dwu-|i trzyletnie umowy", "krótko-|lub długoterminowe", "wewnątrz-|oraz zewnątrzpaństwowy",
            "jedno-|albo dwuosobowe", "ani dwu-|ani trzyletnie", "czy dwu-|czy trzyletnie", "jedno-|bądź dwuosobowe"
        }
    )
    void leavesEveryOtherHyphenAsItWasWritten(String written) {
        assertEquals(text(written), LineEndHyphens.joined(text(written)));
    }

    private static String text(String written) {
        return written.replace('|', '\n').replace('~', '\f');
    }
}
