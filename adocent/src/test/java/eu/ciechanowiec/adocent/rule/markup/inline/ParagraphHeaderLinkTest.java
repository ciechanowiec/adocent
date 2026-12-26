package eu.ciechanowiec.adocent.rule.markup.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A paragraph header opened by a link or a cross-reference is read by the label a reader is shown.
 *
 * <p>Each scenario is written natively in both languages, so the English and the Polish readings are
 * held to the same behavior.
 */
@ParameterizedClass
@EnumSource(Language.class)
class ParagraphHeaderLinkTest {

    private static final ParagraphHeaderCase CASING = new ParagraphHeaderCase(new Vocabulary(Set.of()));

    private static final Map<Language, Map<String, String>> HEADERS = Map.of(
        Language.ENGLISH, Map.ofEntries(
            Map.entry("xref", "xref:#widget[Widgets] in the warehouse"),
            Map.entry("angle", "<<widget,Widgets>> in the warehouse"),
            Map.entry("link", "link:https://example.com[Widgets] in the warehouse"),
            Map.entry("url", "https://example.com[Widgets] in the warehouse"),
            Map.entry("name", "xref:#acme-api[Acme API] limits"),
            Map.entry("later", "Stored xref:#widget[widgets]"),
            Map.entry("empty", "xref:#widget[] in the warehouse"),
            Map.entry("lowerXref", "xref:#widget[widgets] in the warehouse"),
            Map.entry("lowerAngle", "<<widget,widgets>> in the warehouse"),
            Map.entry("lowerUrl", "https://example.com[widgets] in the warehouse"),
            Map.entry("capitalLater", "Stored xref:#widget[Widgets]"),
            Map.entry("body", "The warehouse keeps the widgets until a truck collects them."),
            Map.entry(
                "anchors", """
                    [[widget]]A widget is a part that a factory assembles.

                    [[acme-api]]The catalog is served over the Acme API."""
            )
        ),
        Language.POLISH, Map.ofEntries(
            Map.entry("xref", "xref:#towar[Towary] w magazynie"),
            Map.entry("angle", "<<towar,Towary>> w magazynie"),
            Map.entry("link", "link:https://example.com[Towary] w magazynie"),
            Map.entry("url", "https://example.com[Towary] w magazynie"),
            Map.entry("name", "xref:#acme-api[Acme API] bez limitów"),
            Map.entry("later", "Przechowywane xref:#towar[towary]"),
            Map.entry("empty", "xref:#towar[] w magazynie"),
            Map.entry("lowerXref", "xref:#towar[towary] w magazynie"),
            Map.entry("lowerAngle", "<<towar,towary>> w magazynie"),
            Map.entry("lowerUrl", "https://example.com[towary] w magazynie"),
            Map.entry("capitalLater", "Przechowywane xref:#towar[Towary]"),
            Map.entry("body", "Magazyn przechowuje towary do przyjazdu ciężarówki."),
            Map.entry(
                "anchors", """
                    [[towar]]Fabryka montuje każdy towar z części.

                    [[acme-api]]Katalog jest udostępniany przez Acme API."""
            )
        )
    );

    private final Language language;

    ParagraphHeaderLinkTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"xref", "angle", "link", "url", "name", "later", "empty"})
    void acceptsTheLabelThatOpensTheHeader(String scenario, @TempDir Path root) {
        assertEquals(List.of(), CASING.findings(this.parsed(root, scenario)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"lowerXref", "lowerAngle", "lowerUrl", "capitalLater"})
    void rejectsTheLabelCaseAtTheHeaderOpening(String scenario, @TempDir Path root) {
        assertEquals(
            List.of("7:4"), CASING.findings(this.parsed(root, scenario)).stream()
                .map(finding -> finding.span().startLine() + ":" + finding.span().startColumn())
                .toList()
        );
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String scenario) {
        Path file = root.resolve("document.adoc");
        Files.writeString(
            file, "= Title\n\n" + this.text("anchors") + "\n\n. *" + this.text(scenario) + "*\n+\n"
                + this.text("body") + "\n"
        );
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(file), this.language).parsed();
    }

    private String text(String key) {
        return Objects.requireNonNull(Objects.requireNonNull(HEADERS.get(this.language)).get(key));
    }
}
