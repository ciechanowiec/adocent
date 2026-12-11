package eu.ciechanowiec.adocent.lexicon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

class LexicalCorpusTest {

    @Test
    void refusesAnUnknownCorpusWithoutFallingBackToEmptyWording() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new LexicalCorpus("absent").strings()
        );
        assertTrue(Optional.ofNullable(failure.getMessage()).orElseThrow().contains("absent"));
    }

    @Test
    void refusesReadingReplacementAdviceAsPlainExpressions() {
        assertThrows(FailedRunException.class, () -> new LexicalCorpus("prose/formal-en").strings());
    }

    @ParameterizedTest
    @CsvSource({"en, whilst, while", "pl, tudzież, oraz"})
    void retainsReplacementAdviceForEachLanguage(String language, String pattern, String replacement) {
        LexicalCorpus corpus = new LexicalCorpus("prose/formal-" + language);
        assertEquals(language, corpus.language());
        assertTrue(corpus.replacements().contains(new LexicalReplacement(pattern, replacement)));
    }

    @Test
    void preservesDialectPreferencesSeparatelyFromAcceptedAlternatives() {
        List<SpellingVariants> variants = new LexicalCorpus("english/consistent-spelling").variants();
        assertEquals(new SpellingVariants("advisor", "adviser", false), variants.getFirst());
        assertEquals(new SpellingVariants("centre", "center", true), variants.get(1));
        assertFalse(new LexicalCorpus("polish/consistent-spelling").variants().getFirst().preferred());
    }

    @Test
    void keepsTheOrderAndCaptureReferencesOfAmericanTransformations() {
        List<LexicalReplacement> forms = new LexicalCorpus("english/american-forms").replacements();
        assertEquals(new LexicalReplacement("^(colo|labo)ur(.*)$", "$1r$2"), forms.getFirst());
        assertEquals(new LexicalReplacement("^spelt$", "spelled"), forms.getLast());
    }

    @Test
    void retainsContractionPairsWithoutEncodingTheirSeparator() {
        assertEquals(
            new LexicalReplacement("are not", "aren't"),
            new LexicalCorpus("english/contractions").contractions().getFirst()
        );
    }

    @ParameterizedTest
    @CsvSource({"en, trillion", "pl, bilion"})
    void readsLargeCardinalValuesExactly(String language, String word) {
        CardinalValue cardinal = Optional.ofNullable(
            new LexicalCorpus("citation/counting-" + language).counts().get(word)
        ).orElseThrow();
        assertEquals(new BigInteger("1000000000000"), cardinal.value());
        assertEquals("SCALE", cardinal.kind());
        assertTrue(cardinal.standalone());
    }

    @ParameterizedTest
    @CsvSource({"en, all, scope:all", "pl, wszystek, scope:all"})
    void retainsSharedUniversalIdentities(String language, String word, String identity) {
        assertEquals(identity, new LexicalCorpus("citation/universals-" + language).identities().get(word));
    }

    @Test
    void retainsEveryEnglishActionComplementWithItsReplacement() {
        ActionWording action = new LexicalCorpus("english/action-constructions").actions().getFirst();
        assertEquals(new VerbForms("perform", "performs", "performed", "performing"), action.verb());
        assertEquals(new ActionNoun("analysis", "an", "of", "analyze"), action.noun());
    }

    @ParameterizedTest
    @CsvSource({"en, 9007199254740993.0", "pl, 9.007199254740993e15"})
    void retainsExactIntegralValuesInAlternateJsonNotation(String language, String value) {
        JsonNode catalog = new CatalogSample("citation-lexicons").parsed(
            """
                {"corpora":{"sample":{"kind":"counts","language":"%s",
                "entries":[{"word":"sample","value":%s,"kind":"SCALE","standalone":true}]}}}
                """.formatted(language, value)
        );
        JsonNode corpus = catalog.get("corpora").get("sample");
        CardinalValue cardinal = CardinalValue.read(corpus.get("entries").get(0));
        assertEquals(new BigInteger("9007199254740993"), cardinal.value());
    }

    @Test
    void readsCommencementInflectionsByTheirNames() {
        assertEquals(
            new VerbForms("commence", "commences", "commenced", "commencing"),
            new LexicalCorpus("english/commencement").verbForms()
        );
    }

    @Test
    void retainsTheDistinctPolishHaveConstruction() {
        LightVerbWording have = new LexicalCorpus("polish/light-verbs").lightVerbs().getLast();
        assertEquals("have", have.id());
        assertEquals(List.of("mieć"), have.verbs());
        assertEquals("występować", have.replacements().get("miejsce"));
    }

    @Test
    void retainsCopiesOfCallerOwnedLightVerbCollections() {
        List<String> verbs = new ArrayList<>(List.of("mieć"));
        Map<String, String> replacements = new HashMap<>(Map.of("miejsce", "występować"));
        LightVerbWording retained = new LightVerbWording("have", verbs, replacements);
        verbs.clear();
        replacements.clear();
        assertEquals(List.of("mieć"), retained.verbs());
        assertEquals(Map.of("miejsce", "występować"), retained.replacements());
    }
}
