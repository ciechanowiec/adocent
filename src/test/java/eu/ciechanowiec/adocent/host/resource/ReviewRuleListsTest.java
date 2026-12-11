package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.Collectors;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * The rule lists that initialization writes beside the review skill are the review rule catalog, put
 * in the form an agent reads, so a change to the catalog reaches every project that synchronizes.
 */
class ReviewRuleListsTest {

    private static final JsonNode CATALOG = new CarriedJson("review-rules").parsed();

    private static final String SKILL = "/initialization/.agents/skills/guideline-review/";

    @ParameterizedTest
    @CsvSource({"en, rules.md, README-guideline-writing.adoc", "pl, rules.pl.md, README-guideline-writing.pl.adoc"})
    void shipsRuleListsRenderedFromTheCatalog(String language, String list, String guideline) {
        String expected = String.join(
            "\n", "# Guideline Review Rules", "", "Anchors of the rules in `" + guideline + "`.", "", "## Checks", "",
            items("checks", language), "", "## Procedures", "", items("procedures", language), ""
        );
        assertEquals(expected, new CarriedResource(SKILL + list + ".asset").text());
    }

    private static String items(String group, String language) {
        return CATALOG.required(group).valueStream().map(entry -> item(entry, language))
            .collect(Collectors.joining("\n"));
    }

    private static String item(JsonNode entry, String language) {
        return entry.required(language).valueStream().map(anchor -> '`' + anchor.asString() + '`')
            .collect(Collectors.joining(" ", "- ", ""));
    }
}
