package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LegalType;
import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.notation.CourtAbbreviation;
import eu.ciechanowiec.adocent.notation.CourtRepertory;
import eu.ciechanowiec.adocent.notation.LegalForm;
import eu.ciechanowiec.adocent.notation.LegalJournal;
import eu.ciechanowiec.adocent.notation.LegalRequirement;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;

class LegalSourceCatalogTest {

    @ParameterizedTest
    @EnumSource(LegalType.class)
    void resolvesEveryFormsTypeWordingAndExtraRequiredFields(LegalType type) {
        List<LegalForm> forms = LegalSourceCatalog.forms().stream()
            .filter(form -> type.id().equals(form.type())).toList();
        assertFalse(forms.isEmpty());
        assertEquals(forms.size(), forms.stream().map(LegalForm::id).distinct().count());
        for (Language language : Language.values()) {
            assertEquals(
                forms.size(), forms.stream().map(form -> WordingCatalog.carried().text(form.value(), language))
                    .distinct().count()
            );
        }
        Set<String> fields = new CatalogSample("source-records").parsed().get("types").valueStream()
            .filter(entry -> type.id().equals(entry.get("id").asString())).flatMap(
                entry -> Stream.concat(
                    entry.get("required").valueStream(), entry.get("optional").valueStream()
                )
            ).map(field -> field.get("key").asString()).collect(Collectors.toSet());
        assertTrue(forms.stream().allMatch(form -> fields.containsAll(form.extraRequired())));
        assertTrue(forms.stream().noneMatch(form -> form.lemma().isBlank()));
        assertTrue(forms.stream().allMatch(form -> Set.of("common", "proper").contains(form.letterCase())));
    }

    @Test
    void keepsTitleHeadsSeparateFromScopedLegalForms() {
        assertEquals(
            List.of("Kodeks", "Prawo", "Ordynacja", "Regulamin", "Statut", "Konstytucja"),
            LegalSourceCatalog.titleHeads()
        );
        assertFalse(LegalSourceCatalog.forms().stream().anyMatch(form -> "Kodeks".equalsIgnoreCase(form.lemma())));
        assertEquals(2, LegalSourceCatalog.forms().stream().filter(form -> "uchwała".equals(form.lemma())).count());
        assertTrue(
            LegalSourceCatalog.forms().stream().anyMatch(form -> form.force().filter("historical"::equals).isPresent())
        );
        assertTrue(LegalSourceCatalog.forms().stream().anyMatch(form -> form.force().isEmpty()));
    }

    @Test
    void recognizesJournalIdentityWithoutAcceptingMalformedNotation() {
        assertEquals(
            List.of("DU", "MP", "DzUrz", "DzUrzWoj", "OJEU"),
            LegalSourceCatalog.journals().stream().map(LegalJournal::id).toList()
        );
        LegalJournal journal = LegalSourceCatalog.journals().getFirst();
        assertTrue(journal.recognizes("Dz.U. 2024 poz. 18"));
        assertFalse(journal.accepts("Dz.U. 2024 poz. 18"));
        assertTrue(journal.accepts("Dz. U. z 2024 r. poz. 18"));
        assertFalse(journal.recognizes("A note about the journal"));
    }

    @Test
    void resolvesConditionalFieldsAndControlledValuesThroughTheSameWordingCatalog() {
        for (LegalRequirement requirement : LegalSourceCatalog.requirements()) {
            assertEquals(requirement.field(), WordingCatalog.carried().fieldIdentity(requirement.field()).id());
            assertTrue(
                requirement.extraRequired().stream().allMatch(
                    field -> WordingCatalog.carried().fieldIdentity(field).id().equals(field)
                )
            );
            assertTrue(LegalSourceCatalog.values("act-character").contains(requirement.value()));
        }
        assertControlledLabels();
        assertTrue(
            LegalSourceCatalog.forms().stream().flatMap(form -> form.characters().stream())
                .allMatch(LegalSourceCatalog.values("act-character")::contains)
        );
    }

    private static void assertControlledLabels() {
        for (String shape : List.of("act-character", "act-standing", "finality")) {
            assertValueLabels(shape);
        }
    }

    private static void assertValueLabels(String shape) {
        for (LegalValue value : LegalSourceCatalog.values(shape)) {
            assertFalse(WordingCatalog.carried().text(value, Language.ENGLISH).isBlank());
            assertFalse(WordingCatalog.carried().text(value, Language.POLISH).isBlank());
        }
    }

    @Test
    void listsTheControlledValuesOfEveryShapeThatDeclaresThemInCatalogOrder() {
        JsonNode shapes = new CatalogSample("source-records").parsed().get("shapes");
        List<LegalValue> expected = shapes.propertyStream()
            .filter(shape -> shape.getValue().has("values"))
            .flatMap(shape -> LegalSourceCatalog.values(shape.getKey()).stream())
            .toList();
        assertFalse(expected.isEmpty());
        assertNull(shapes.get("text").get("values"));
        assertEquals(expected, LegalSourceCatalog.values());
        assertEquals(
            shapes.valueStream().filter(shape -> shape.has("values")).mapToInt(shape -> shape.get("values").size())
                .sum(),
            LegalSourceCatalog.values().size()
        );
    }

    @Test
    void keepsCourtVocabularyInTheInstrumentTracedCatalog() {
        List<CourtRepertory> repertories = LegalSourceCatalog.repertories();
        assertEquals(repertories.size(), repertories.stream().map(CourtRepertory::id).distinct().count());
        assertTrue(repertories.stream().allMatch(repertory -> Set.of("polish", "eu").contains(repertory.legalOrder())));
        assertTrue(repertories.stream().anyMatch(repertory -> repertory.symbols().contains("ACa")));
        JsonNode definitions = new CatalogSample("source-records").parsed().get("repertories");
        assertTrue(
            definitions.valueStream().allMatch(entry -> entry.get("basis").get("url").asString().startsWith("https://"))
        );
        assertTrue(
            definitions.valueStream().noneMatch(entry -> entry.get("basis").get("provisions").asString().isBlank())
        );
    }

    @Test
    void pairsEveryCourtAbbreviationWithTheNameTheSameRepertoriesAccept() {
        List<CourtAbbreviation> courts = LegalSourceCatalog.courtAbbreviations();
        List<CourtRepertory> repertories = LegalSourceCatalog.repertories();
        assertEquals(courts.size(), courts.stream().map(CourtAbbreviation::abbreviation).distinct().count());
        for (CourtAbbreviation court : courts) {
            assertTrue(
                repertories.stream().anyMatch(repertory -> repertory.covers(court.abbreviation())), court.abbreviation()
            );
            assertTrue(
                repertories.stream().allMatch(
                    repertory -> repertory.covers(court.abbreviation()) == repertory.covers(court.name())
                ), court.name()
            );
        }
    }

    @Test
    void rejectsACourtAbbreviationThatIsNotUppercase() {
        String source = new CarriedResource("/reference/source-records.json").text();
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("source-records").validate(
                source.replace("\"abbreviation\": \"SN\"", "\"abbreviation\": \"Sn\"")
            )
        );
    }

    @Test
    void rejectsUndeclaredFormPropertiesAndFieldShapes() {
        String source = new CarriedResource("/reference/source-records.json").text();
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("source-records").validate(
                source.replace("\"lemma\": \"ustawa\"", "\"lemma\": \"ustawa\", \"configurable\": true")
            )
        );
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("source-records").validate(
                source.replace("\"shape\": \"act-standing\"", "\"shape\": \"draft-act\"")
            )
        );
    }
}
