package eu.ciechanowiec.adocent.rule.markup.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Native description-list terms distinguished from double colons displayed in ordinary text.
 */
@ParameterizedClass
@EnumSource(Language.class)
class SplitCodeDlistTest {

    private static final Path INPUT = Path.of("README.adoc");

    private static final String BROKEN = "Set `namespace:: value` in the configuration file.";

    private static final int SOURCE_LINE = 3;

    private static final int DELIMITER_COLUMN = 15;

    private static final int TABLE_ROW_LINE = 5;

    @TempDir
    private Path root;

    private final Language language;

    SplitCodeDlistTest(Language language) {
        this.language = language;
    }

    @Test
    void acceptsTheReadmeExampleAsAnIntactCodeSpanInANumberedParagraph() {
        String body = ". A value containing text such as `Title:: A Guide to Type:: Markers` remains one Title field.";
        assertEquals(List.of(), new SplitCodeDlist().findings(this.parsed(body)));
        try (Asciidoctor engine = Asciidoctor.Factory.create()) {
            String html = engine.convert(body, Options.builder().safe(SafeMode.SECURE).standalone(false).build());
            assertTrue(html.contains("<code>Title:: A Guide to Type:: Markers</code>"), html);
            assertFalse(html.contains("<dl>"), html);
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". Set `namespace:: value` in the configuration file.",
            "[cols=\"a\"]\n|===\n|. Set `namespace:: value` in the configuration file.\n|===",
            "[source,text]\n----\nSet `namespace:: value` in the configuration file.\n----",
            "////\nSet `namespace:: value` in the configuration file.\n////",
            "`namespace`:: The configured value.",
            "`namespace` :: The configured value.",
            "Set `namespace;; value` in the configuration file."
        }
    )
    void acceptsOtherContextsAndBalancedNativeTerms(String body) {
        assertEquals(List.of(), new SplitCodeDlist().findings(this.parsed(body)), body);
    }

    @ParameterizedTest
    @ValueSource(strings = {"::", ":::", "::::"})
    void reportsTheActualDelimiterOfABrokenNativeTerm(String delimiter) {
        ParsedDocument parsed = this.parsed("Set `namespace" + delimiter + " value` in the configuration file.");
        assertEquals(
            List.of(new SourceSpan(INPUT, SOURCE_LINE, DELIMITER_COLUMN, SOURCE_LINE, DELIMITER_COLUMN)),
            new SplitCodeDlist().findings(parsed).stream().map(Finding::span).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "\t", "   "})
    void reportsTheDelimiterOfABrokenTermWrittenWithBlanksBeforeIt(String blanks) {
        String body = "Set `namespace" + blanks + ":: value` in the configuration file.";
        int column = body.indexOf("::") + 1;
        assertEquals(
            List.of(new SourceSpan(INPUT, SOURCE_LINE, column, SOURCE_LINE, column)),
            new SplitCodeDlist().findings(this.parsed(body)).stream().map(Finding::span).toList()
        );
        try (Asciidoctor engine = Asciidoctor.Factory.create()) {
            String html = engine.convert(body, Options.builder().safe(SafeMode.SECURE).standalone(false).build());
            assertTrue(html.contains("<dl>"), html);
        }
    }

    @Test
    void confirmsThatTheFailingExampleReallyCreatesADescriptionList() {
        assertEquals(1, new SplitCodeDlist().findings(this.parsed(BROKEN)).size());
        try (Asciidoctor engine = Asciidoctor.Factory.create()) {
            String html = engine.convert(BROKEN, Options.builder().safe(SafeMode.SECURE).standalone(false).build());
            assertTrue(html.contains("<dl>"), html);
            assertTrue(html.contains("Set `namespace"), html);
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". The configuration follows.\n+\nSet `namespace:: value` in the configuration file.",
            "[quote]\n____\nSet `namespace:: value` in the configuration file.\n____",
            "Outer:: Description.\n+\nSet `namespace::: value` in the configuration file.",
            "Outer:: Description.\n+\n[cols=\"a\"]\n|===\na|Set `namespace:: value`\n|===",
            """
                . Write the controller.
                +
                ----
                return view;
                ----
                +
                For a partial update, `view` returns `tasks/list :: results`, the fragment of `tasks/list.html`."""
        }
    )
    void reportsBrokenTermsInNestedNativeContexts(String body) {
        assertEquals(1, new SplitCodeDlist().findings(this.parsed(body)).size(), body);
    }

    @Test
    void leavesATermUnassessedWhenTheParserReportsItBelowAFollowingConditional() {
        String body = BROKEN + "\nifdef::undefined[]\nSkipped.\nendif::[]";
        assertEquals(List.of(), new SplitCodeDlist().findings(this.parsed(body)));
        assertEquals(
            1, new SplitCodeDlist().findings(this.parsed(BROKEN + "\n\nifdef::undefined[]\nendif::[]")).size()
        );
    }

    @Test
    @SneakyThrows
    void retainsThePhysicalLocationOfEveryRepeatedInclude() {
        Path included = Path.of("fragment.adoc");
        Files.writeString(this.root.resolve(included), BROKEN + "\n");
        ParsedDocument parsed = this.parsed("include::fragment.adoc[]\n\ninclude::fragment.adoc[]");
        SourceSpan location = new SourceSpan(included, 1, DELIMITER_COLUMN, 1, DELIMITER_COLUMN);
        assertEquals(
            List.of(location, location), new SplitCodeDlist().findings(parsed).stream().map(Finding::span).toList()
        );
    }

    @Test
    void doesNotBorrowTheSameTextFromAnAdjacentCell() {
        String row = "|. Set `namespace:: value` |Set `namespace:: value`";
        ParsedDocument parsed = this.parsed("[cols=\"a,a\"]\n|===\n" + row + "\n|===");
        int column = row.lastIndexOf("::") + 1;
        assertEquals(
            List.of(new SourceSpan(INPUT, TABLE_ROW_LINE, column, TABLE_ROW_LINE, column)),
            new SplitCodeDlist().findings(parsed).stream().map(Finding::span).toList()
        );
    }

    @SneakyThrows
    private ParsedDocument parsed(String body) {
        Path input = this.root.resolve(INPUT);
        Files.writeString(input, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
