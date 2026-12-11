package eu.ciechanowiec.adocent.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.CorrespondenceField;
import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class WordingCatalogTest {

    private static final String TEXT = new CarriedResource("/reference/wording.json").text();

    private static final String SCHEMA = new CarriedResource("/reference/wording.schema.json").text();

    @Test
    void resolvesBothSpellingsToOneFieldIdentity() {
        WordingCatalog catalog = WordingCatalog.carried();
        assertEquals(Optional.of(CorrespondenceField.SENT_ON), catalog.field("Wysłano"));
        assertEquals(catalog.field("Sent on"), catalog.field("Wysłano"));
        assertEquals("Wysłano", catalog.text(CorrespondenceField.SENT_ON, Language.POLISH));
        assertTrue(catalog.field("sent on").isEmpty());
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void resolvesEverySourceTypeAndPreservesItsLanguage(Language language) {
        WordingCatalog catalog = WordingCatalog.carried();
        for (SourceType type : SourceType.values()) {
            assertEquals(Optional.of(type), catalog.type(catalog.text(type, language)));
        }
        assertTrue(catalog.type("Not a source type").isEmpty());
    }

    @Test
    void requiresStatusAndInferenceWordBoundaries() {
        WordingCatalog catalog = WordingCatalog.carried();
        assertEquals(Optional.of("roboczy"), catalog.prefix(MarkerWording.STATUS_DRAFT, "roboczy, wersja 3"));
        assertEquals(Optional.of("final"), catalog.prefix(MarkerWording.STATUS_FINAL, "final"));
        assertTrue(catalog.prefix(MarkerWording.STATUS_FINAL, "finalized").isEmpty());
        assertTrue(catalog.prefix(MarkerWording.STATUS_FINAL, "final_value").isEmpty());
        assertTrue(catalog.prefix(MarkerWording.STATUS_FINAL, "final2").isEmpty());
        assertEquals(
            Optional.of("Wniosek na podstawie:"), catalog.prefix(
                MarkerWording.INFERENCE, "Wniosek na podstawie: <<record>>"
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " Tytuł", "Tytuł ", "Nadawca"})
    void rejectsBlankPaddedOrAmbiguousFieldWording(String value) {
        assertThrows(FailedRunException.class, () -> WordingCatalog.of(TEXT.replace("Tytuł", value), SCHEMA));
    }

    @Test
    void rejectsCrossLanguageFieldAmbiguity() {
        assertThrows(FailedRunException.class, () -> WordingCatalog.of(TEXT.replace("Tytuł", "Sender"), SCHEMA));
    }

    @Test
    void rejectsAConceptTheApplicationDoesNotDeclare() {
        assertThrows(
            FailedRunException.class, () -> WordingCatalog.of(
                TEXT.replace("source.field.title", "source.field.unknown"), SCHEMA
            )
        );
    }

    @Test
    void rejectsAnUnsupportedOrMissingLanguage() {
        assertThrows(FailedRunException.class, () -> WordingCatalog.of(TEXT.replace("\"pl\":", "\"de\":"), SCHEMA));
    }

    @Test
    void rejectsDuplicateJsonKeysBeforeTheyCanOverwriteWording() {
        String duplicate = TEXT.replace("\"terms\": {", "\"terms\": {}, \"terms\": {");
        assertThrows(FailedRunException.class, () -> WordingCatalog.of(duplicate, SCHEMA));
    }

    @Test
    void rejectsUnreadableJson() {
        assertThrows(FailedRunException.class, () -> WordingCatalog.of("{", SCHEMA));
    }

    @Test
    void reportsTheLocalSpellingOnlyWhenTheWrittenLanguageDiffers() {
        assertTrue(
            new WrittenTerm(CommonField.TITLE, "Title").problem(Language.POLISH).orElseThrow().contains("Tytuł")
        );
        assertFalse(new WrittenTerm(CommonField.TITLE, "Title").problem(Language.ENGLISH).isPresent());
        assertEquals(
            Optional.of(MarkerWording.UNKNOWN), WordingCatalog.carried().find(
                List.of(MarkerWording.UNKNOWN), "nie ustalono"
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Napisz to po polsku: '%s'.", "Napisz to po polsku: '%s' -> '%d'.",
            "Napisz to po polsku: '%1$s' -> '%3$s'.",
            "Napisz to po polsku: '%s' -> '%s' -> '%s'."
        }
    )
    void rejectsAMessageWhosePolishWordingFillsOtherArgumentsThanItsEnglishWording(String polish) {
        String changed = TEXT.replace("Napisz to po polsku: '%s' -> '%s'.", polish);
        assertThrows(FailedRunException.class, () -> WordingCatalog.of(changed, SCHEMA));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Napisz to po polsku: '%2$s' <- '%1$s'.", "Napisz 100%% po polsku: '%s' -> '%s'.%n"})
    void acceptsAMessageThatReordersOrRepeatsNoArgumentOfTheOtherLanguage(String polish) {
        String changed = TEXT.replace("Napisz to po polsku: '%s' -> '%s'.", polish);
        assertEquals(
            polish.formatted("a", "b"), WordingCatalog.of(changed, SCHEMA).formatted(
                LegalProseWording.REPLACEMENT, Language.POLISH, "a", "b"
            )
        );
    }

    @Test
    void wordsAFindingInTheLanguageOfTheCheckedTextAndKeepsTheQuotedWording() {
        WordingCatalog catalog = WordingCatalog.carried();
        assertEquals(
            "Zachowaj wielkość liter z definicji: 'Klient'",
            catalog.formatted(MarkupMessage.DEFINITION_CASE, Language.POLISH, "Klient")
        );
        assertEquals(
            "Use the defined capitalization 'Klient'",
            catalog.formatted(MarkupMessage.DEFINITION_CASE, Language.ENGLISH, "Klient")
        );
    }

    @Test
    void refusesAnUnknownSourceFieldIdentity() {
        assertThrows(FailedRunException.class, () -> WordingCatalog.carried().fieldIdentity("unknown"));
    }
}
