package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.vocabulary.TermText.ItalicSpan;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TermTextTest {

    private static final String NAME = "Regional Colour Council";

    private static final String COMPONENT = "Colour";

    private static final Pattern TERM = TermText.bounded(NAME, 0);

    @ParameterizedTest
    @ValueSource(strings = {"The _Sign in_ button.", "The __Sign in__ button."})
    void recognizesTheCompleteItalicContent(String wording) {
        String label = "Sign in";
        int from = wording.indexOf(label);
        assertEquals(List.of(new ItalicSpan(from, from + label.length())), new TermText(wording).italics());
    }

    @ParameterizedTest
    @ValueSource(strings = {"The _Sign", "in_ button"})
    void rejectsRangesCrossingEitherItalicBoundary(String fragment) {
        String wording = "The _Sign in_ button.";
        int from = wording.indexOf(fragment);
        ItalicSpan span = new TermText(wording).italics().getFirst();
        assertFalse(span.contains(from, from + fragment.length()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The Sign in button.", "The _Sign in button_.", "The _new Sign in_ button.",
            "The \\_Sign in_ button.", "The _Sign in\\_ button.", "The _Sign in__ button.",
            "The __Sign in_ button.", "The prefix_Sign in_ button.", "The _Sign in_suffix button.",
            "The _Sign in button."
        }
    )
    void rejectsPartialOrInvalidItalicContent(String wording) {
        String label = "Sign in";
        int from = wording.indexOf(label);
        assertFalse(new TermText(wording).italics().contains(new ItalicSpan(from, from + label.length())));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The Regional Colour Council arrived.",
            "The _Regional Colour Council_ (RCC) arrived.",
            "The _Regional Colour Council (RCC)_ arrived.",
            "The __Regional Colour Council (RCC)__ arrived.",
            "The _new Regional Colour Council_ arrived.",
            "The __new Regional Colour Council (RCC)__ arrived.",
            "The Regional Colour Council's report arrived.",
            "The Regional Colour Council-led study arrived.",
            "The _Regional Colour Council-led study_ arrived."
        }
    )
    void recognizesTheExactNameWithinValidItalicWording(String wording) {
        int from = wording.indexOf(COMPONENT);
        assertFalse(new TermText(wording).outside(TERM, from, from + COMPONENT.length()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "prefix_Regional Colour Council (RCC)_",
            "_Regional Colour Council (RCC)_suffix",
            "\\_Regional Colour Council (RCC)_",
            "_Regional Colour Council (RCC)__",
            "__Regional Colour Council (RCC)_",
            "_Regional Colour Council (RCC)",
            "_Regional Colour Council (RCC)\\_",
            "Another Regional Colour Councils report"
        }
    )
    void retainsFindingsWhenTheNameHasNoValidBoundary(String wording) {
        int from = wording.indexOf(COMPONENT);
        assertTrue(new TermText(wording).outside(TERM, from, from + COMPONENT.length()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Name/lib", "_Name/lib_", "__Name/lib (NL)__", "(Name/lib)."})
    void recognizesComponentsOfPunctuatedTerms(String wording) {
        int from = wording.indexOf("lib");
        assertFalse(new TermText(wording).outside(TermText.complete("Name/lib", 0), from, from + "lib".length()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"preName/lib", "Name/library", "Name/lib-extra", "prefix/Name/lib", "Name/lib.2"})
    void rejectsComponentsOfLongerIdentifiers(String wording) {
        int from = wording.indexOf("lib");
        assertTrue(new TermText(wording).outside(TermText.complete("Name/lib", 0), from, from + "lib".length()));
    }

    @Test
    void includesOnlyTheDelimitersTouchingTheFinding() {
        String wording = "_Zzzxqq Product (ZP)_";
        TermText text = new TermText(wording);
        Pattern name = TermText.bounded("Zzzxqq Product", 0);
        assertFalse(text.outside(name, 0, "_Zzzxqq".length()));
        assertTrue(text.outside(name, 0, wording.length()));
        assertTrue(text.outside(name, 0, 1));
        assertTrue(text.outside(name, 0, 0));
    }

    @Test
    void preservesTheChosenCasePolicyAndQuotesPunctuationLiterally() {
        String wording = "API 2.0";
        assertTrue(new TermText(wording).outside(TermText.bounded("api 2.0", 0), 0, wording.length()));
        assertFalse(
            new TermText(wording).outside(TermText.bounded("api 2.0", Pattern.CASE_INSENSITIVE), 0, wording.length())
        );
        assertTrue(new TermText("API 2x0").outside(TermText.bounded(wording, 0), 0, wording.length()));
        assertTrue(new TermText("API 2.0.1").outside(TermText.complete(wording, 0), 0, wording.length()));
    }
}
