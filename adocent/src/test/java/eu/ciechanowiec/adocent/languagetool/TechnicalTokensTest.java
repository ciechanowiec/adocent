package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;
import java.util.regex.MatchResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TechnicalTokensTest {

    @ParameterizedTest
    @ValueSource(strings = {"CI/CD", "TCP/IP", "I/O", "UI/UX", "B2B/B2C", "3D/2D", "TCP/IP/UDP"})
    void recognizesCompleteUppercaseTechnicalTokens(String token) {
        TechnicalTokens technical = new TechnicalTokens("(" + token + ").");
        assertEquals(List.of(token), technical.tokens().stream().map(MatchResult::group).toList());
        assertEquals(token.length() + 3, technical.shown().length());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"24/7", "TCP/24", "24/TCP", "tcp/IP", "CI/Cd", "CI / CD", "/CI/CD", "CI/CD/",
            "fooCI/CD", "CI/CDfoo", "CI/CD_abc", "CI/CD-thing", "x.CI/CD", "CI/CD.json", "żCI/CD", "CI/CDą"}
    )
    void leavesFractionsMixedCaseAndIdentifierComponentsUntouched(String text) {
        assertEquals(text, new TechnicalTokens(text).shown());
    }

    @Test
    void preservesTextOffsetsAndTheIdentityOfRepeatedTokens() {
        String text = "CI/CD UI/UX I/O CI/CD.";
        TechnicalTokens technical = new TechnicalTokens(text);
        String shown = technical.shown();
        List<String> names = technical.tokens().stream()
            .map(token -> shown.substring(token.start(), token.end())).toList();
        assertEquals(text.length(), shown.length());
        assertNotEquals(names.getFirst(), names.get(1));
        assertEquals(names.getFirst(), names.getLast());
        assertEquals(text.indexOf('.'), shown.indexOf('.'));
    }

    @Test
    void avoidsNamesAlreadyWrittenInTheSentence() {
        String text = "Q0000 CI/CD UI/UX q0001.";
        TechnicalTokens technical = new TechnicalTokens(text);
        String shown = technical.shown();
        assertEquals(text.length(), shown.length());
        assertEquals("Q0000", shown.substring(0, text.indexOf(' ')));
        assertFalse(
            technical.tokens().stream().anyMatch(
                token -> List.of("Q0000", "Q0001").contains(shown.substring(token.start(), token.end()))
            )
        );
    }
}
