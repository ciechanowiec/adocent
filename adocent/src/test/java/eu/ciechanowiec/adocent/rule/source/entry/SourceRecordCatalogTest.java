package eu.ciechanowiec.adocent.rule.source.entry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;

class SourceRecordCatalogTest {

    @Test
    void suppliesEverySourceTypeExactlyOnce() {
        List<SourceType> declared = SourceRecords.types().stream().map(SourceTypes::name).toList();
        assertEquals(Arrays.asList(SourceType.values()), declared);
        assertEquals(declared.size(), declared.stream().distinct().count());
    }

    private static Stream<FieldShape> fieldShapes() {
        return FieldShape.values().stream();
    }

    @ParameterizedTest
    @MethodSource("fieldShapes")
    void acceptsTheFieldShapeExamplesPublishedInTheManual(FieldShape shape) {
        JsonNode shapes = new CarriedJson("source-records").parsed().get("shapes");
        JsonNode examples = shapes.get(shape.name().toLowerCase(Locale.ROOT).replace('_', '-')).get("examples");
        for (Language language : Language.values()) {
            assertTrue(
                examples.get(language.label()).valueStream().allMatch(
                    example -> shape.fits(example.asString(), language)
                ),
                shape + ": " + language
            );
        }
    }

    @ParameterizedTest
    @MethodSource("fieldShapes")
    void wordsTheFormOfEveryFieldShapeInEachLanguage(FieldShape shape) {
        String english = shape.expected(Language.ENGLISH);
        String polish = shape.expected(Language.POLISH);
        assertTrue(!english.isBlank() && !polish.isBlank() && !english.equals(polish), shape.name());
    }

    @Test
    void namesEveryAccessClassInEachLanguage() {
        assertEquals(
            List.of(
                List.of("archived file", "web", "request", "not archived"),
                List.of("plik zarchiwizowany", "źródło internetowe", "zlecenie", "źródło niezarchiwizowane")
            ),
            Stream.of(Language.ENGLISH, Language.POLISH).map(
                language -> SourceRecords.classes().stream()
                    .map(kind -> WordingCatalog.carried().text(kind.label(), language)).toList()
            ).toList()
        );
    }
}
