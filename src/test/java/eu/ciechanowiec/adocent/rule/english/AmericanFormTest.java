package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * How the American spelling offered for a British word is formed.
 *
 * <p>Every family of the British spelling corpus has an example here, and the case the word was
 * written in carries over to its American spelling.
 */
class AmericanFormTest {

    @ParameterizedTest
    @CsvSource(
        {
            "colour,color", "colourful,colorful", "labourers,laborers", "centre,center", "centred,centered",
            "centring,centering", "kilometres,kilometers", "millilitre,milliliter", "fibres,fibers",
            "theatre,theater", "organised,organized", "harmonisation,harmonization", "recognising,recognizing",
            "travelling,traveling", "labelled,labeled", "counsellors,counselors", "marvellous,marvelous",
            "pretences,pretenses", "smouldering,smoldering", "storey,story", "storeys,stories",
            "acknowledgements,acknowledgments", "fulfils,fulfills", "learnt,learned", "spelt,spelled",
            "dreamt,dreamed", "spoilt,spoiled", "Organised,Organized", "COLOUR,COLOR"
        }
    )
    void spellsTheWordTheAmericanWay(String british, String american) {
        assertEquals(american, new AmericanForm(british).american());
    }
}
