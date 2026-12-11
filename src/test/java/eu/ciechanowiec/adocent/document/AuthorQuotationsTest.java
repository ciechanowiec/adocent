package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AuthorQuotationsTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
            He calls it "`white`" in `code` here.|He calls it " white " in        here.
            Nazywa to '`białym`' w `kodzie` tutaj.|Nazywa to ' białym ' w          tutaj.
            The patients`' views and `code` stay.|The patients'  views and        stay.
            Poradnik Patients`' Guide i `kod` zostają.|Poradnik Patients'  Guide i       zostają.
            """
    )
    void readsQuotationMarksAndApostrophesAsPunctuationAroundWording(
        String written, String read, @TempDir Path workspace
    ) {
        assertEquals(read, maskedOf(workspace, written).masked().at(1).text());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
            It is "`white`" in `code` here.|It is "       " in        here.|It is   white   in        here.
            Nazywa to '`białym`' tutaj.|Nazywa to '        ' tutaj.|Nazywa to   białym   tutaj.
            The patients`' "`own`" views.|The patients'  "     " views.|The patients'    own   views.
            """
    )
    void leavesQuotationsOutOfGrammarAndTheirMarksOutOfWords(
        String written, String unquoted, String opened, @TempDir Path workspace
    ) {
        AuthorWording wording = maskedOf(workspace, written);
        assertEquals(unquoted, wording.maskedWithoutQuotations().at(1).text());
        assertEquals(opened, wording.maskedWithQuotations().at(1).text());
    }

    private static AuthorWording maskedOf(Path workspace, String written) {
        return new AuthorWording(new Fixtures(workspace).sources(written + System.lineSeparator()));
    }
}
