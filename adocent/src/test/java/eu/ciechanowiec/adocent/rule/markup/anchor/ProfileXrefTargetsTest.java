package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Which cross-references a conversion profile breaks by leaving their anchors out.
 *
 * <p>Every scenario is written once in English and once in Polish, with the same markup around prose
 * of the language, so the check reads both languages alike.
 */
@ParameterizedClass
@EnumSource(Language.class)
class ProfileXrefTargetsTest {

    private static final String PROFILE = "external";

    private static final Map<String, String> EXTERNAL = Map.of(PROFILE, "");

    private static final String ENDIF = "\nendif::[]";

    private static final String WITHOUT = "\n\nifndef::external[]\n";

    private static final String ANCHOR = "[[terms]]\n";

    private final Language language;

    ProfileXrefTargetsTest(Language language) {
        this.language = language;
    }

    @Test
    void reportsAReferenceToASectionTheProfileLeavesOut(@TempDir Path root) {
        List<Finding> found = this.findings(
            root, EXTERNAL,
            this.reference() + "\n\nifndef::external[]\n[[terms]]\n== " + this.title() + "\n\n"
                + this.prose() + ENDIF
        );
        assertEquals(List.of("3:" + this.column()), places(found));
        assertEquals(
            WordingCatalog.carried().formatted(MarkupMessage.PROFILE_TARGET, this.language, "external", "terms"),
            found.getFirst().message()
        );
    }

    @Test
    void reportsAReferenceToABlockAnchorTheProfileLeavesOut(@TempDir Path root) {
        List<Finding> found = this.findings(
            root, EXTERNAL,
            this.reference() + WITHOUT + ANCHOR + this.prose() + ENDIF
        );
        assertEquals(List.of("3:" + this.column()), places(found));
    }

    @Test
    void decidesAnEvaluatedConditionalAgainstTheProfileOverTheDocumentDeclaration(@TempDir Path root) {
        List<Finding> found = this.findings(
            root, Map.of("audience", PROFILE),
            ":audience: internal\n\n" + this.reference() + "\n\nifeval::[\"{audience}\" == \"internal\"]\n"
                + "[[terms]]\n" + this.prose() + ENDIF
        );
        assertEquals(List.of("5:" + this.column()), places(found));
    }

    @Test
    void reportsAReferenceToAnAnchorAnIncludedFileHoldsUnderTheConditional(@TempDir Path root) {
        this.written(root, "terms.adoc", "[[terms]]\n" + this.prose() + "\n");
        List<Finding> found = this.findings(
            root, EXTERNAL,
            this.reference() + "\n\nifndef::external[]\ninclude::terms.adoc[]\nendif::[]"
        );
        assertEquals(List.of("3:" + this.column()), places(found));
    }

    @Test
    void passesOverAReferenceTheProfileLeavesOutTogetherWithItsAnchor(@TempDir Path root) {
        assertEquals(
            List.of(), this.findings(
                root, EXTERNAL,
                "ifndef::external[]\n" + this.reference() + "\n\n[[terms]]\n" + this.prose() + ENDIF
            )
        );
    }

    @Test
    void passesOverAProfileSettingAnAttributeNoConditionalTests(@TempDir Path root) {
        assertEquals(
            List.of(), this.findings(
                root, Map.of("revdate", "October 2026"),
                this.reference() + WITHOUT + ANCHOR + this.prose() + ENDIF
            )
        );
    }

    @Test
    void passesOverAProfileThatKeepsTheAnchorTheDocumentWithoutAProfileLeavesOut(@TempDir Path root) {
        assertEquals(
            List.of(), this.findings(
                root, EXTERNAL,
                this.reference() + "\n\nifdef::external[]\n[[terms]]\n" + this.prose() + ENDIF
            )
        );
    }

    @Test
    void leavesAReferenceResolvingNowhereToTheRuleWithoutAProfile(@TempDir Path root) {
        assertEquals(
            List.of(), this.findings(
                root, EXTERNAL,
                this.reference() + "\n\nifndef::external[]\n[[other]]\n" + this.prose() + ENDIF
            )
        );
    }

    @Test
    void honorsAnAttributeTheDocumentSetsBeforeTheConditional(@TempDir Path root) {
        assertEquals(
            List.of(), this.findings(
                root, Map.of("audience", PROFILE),
                ":show-terms:\n\n" + this.reference() + "\n\nifdef::show-terms[]\n[[terms]]\n" + this.prose()
                    + ENDIF
            )
        );
    }

    private List<Finding> findings(Path root, Map<String, String> attributes, String body) {
        ParsedDocument parsed = this.parsed(root, body);
        return new ProfileXrefTargets(PROFILE, attributes).findings(parsed);
    }

    private static List<String> places(List<Finding> found) {
        return found.stream()
            .map(finding -> finding.span().startLine() + ":" + finding.span().startColumn())
            .toList();
    }

    private String reference() {
        return this.language == Language.POLISH
            ? "Warunki opisuje xref:#terms[sekcja warunków]."
            : "The terms are described in xref:#terms[the terms section].";
    }

    private int column() {
        return this.reference().indexOf("xref:") + 1;
    }

    private String title() {
        return this.language == Language.POLISH ? "Warunki" : "Terms";
    }

    private String prose() {
        return this.language == Language.POLISH
            ? "Płatność następuje w ciągu trzydziestu dni."
            : "Payment is due within thirty days.";
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String body) {
        String name = this.language == Language.POLISH ? "book.pl.adoc" : "book.adoc";
        Path path = this.written(root, name, "= Book\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(path), this.language).parsed();
    }

    @SneakyThrows
    private Path written(Path root, String name, String text) {
        return Files.writeString(root.resolve(name), text);
    }
}
