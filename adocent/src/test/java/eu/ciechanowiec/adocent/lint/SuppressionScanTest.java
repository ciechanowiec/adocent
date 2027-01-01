package eu.ciechanowiec.adocent.lint;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A directive written as an attribute is found wherever it stands in its list and however long the list is.
 */
class SuppressionScanTest {

    private static final String DIRECTIVE = "adocent-disable-next-line=\"first,second\"";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[%s]", "[<text>,%s]", "[%s,<text>]", "[role=\"<text>, ]\", %s]", "[%s,title=\"<text>, ]\"] ",
            "[[<text>,%s]", "[title=\"adocent-enable=<text>\",%s]", "[x adocent-enable=<text>,%s]"
        }
    )
    void readsADirectiveInAListOfAnyLength(String list) {
        assertEquals(List.of(List.of("first", "second")), rules(list, "text"));
        assertEquals(List.of(List.of("first", "second")), rules(list, "retained ".repeat(12_000).strip()));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[<text>]", "[<text>,%s", "[title=\"<text>,%s\"]", "[title=\"<text>,%s]",
            "[<text>] %s", "[<text> %s]"
        }
    )
    void readsNoDirectiveOutsideACompleteListOfAnyLength(String list) {
        assertEquals(List.of(), rules(list, "text"));
        assertEquals(List.of(), rules(list, "retained ".repeat(12_000).strip()));
    }

    private static List<List<String>> rules(String list, String text) {
        String line = list.formatted(DIRECTIVE).replace("<text>", text);
        DocumentSource source = new DocumentSource(List.of(new SourceLine(Path.of("document.adoc"), 1, line)));
        return new SuppressionScan(source).directives().stream().map(SuppressionDirective::rules).toList();
    }
}
