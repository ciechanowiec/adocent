package eu.ciechanowiec.adocent.rule.structure.fragment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The language declaration after the required document header and the later declarations that
 * would change the header.
 *
 * <p>The fixtures show a fragment that a document changes. What lies past a complete fragment is
 * exercised here in every document language: the declaration that states the language, and an
 * attribute of the header that the document declares again further down.
 */
@ParameterizedClass
@EnumSource(Language.class)
class DocumentHeaderTest {

    private static final String TITLE = "= Title";

    private static final String ALPHA = "== Alpha";

    private static final String PROSE = "Body prose.";

    private static final String BLANK = "";

    private final Language language;

    private final String declaration;

    DocumentHeaderTest(Language language) {
        this.language = language;
        this.declaration = ":lang: " + language.label();
    }

    @Test
    void acceptsAHeaderFollowedByTheDeclarationOfTheDocumentLanguage(@TempDir Path root) {
        assertEquals(List.of(), this.messages(root, this.document(this.declaration)));
    }

    @Test
    void reportsAHeaderWithoutTheDeclarationOfTheDocumentLanguage(@TempDir Path root) {
        String text = this.document();
        List<Finding> findings = new StructureWorkspace(root, this.language).findings(text, DocumentHeader::new);
        assertEquals(List.of(this.undeclared()), findings.stream().map(Finding::message).toList());
        assertEquals(fragment("htmlPreamble").getFirst(), lineOf(text, findings.getFirst()));
    }

    @Test
    void reportsTheDeclarationOfAnotherLanguageWhereItStands(@TempDir Path root) {
        String other = Arrays.stream(Language.values())
            .filter(candidate -> candidate != this.language)
            .findFirst()
            .orElseThrow()
            .label();
        String text = this.document(":lang: " + other);
        List<Finding> findings = new StructureWorkspace(root, this.language).findings(text, DocumentHeader::new);
        assertEquals(List.of(this.undeclared()), findings.stream().map(Finding::message).toList());
        assertEquals(":lang: " + other, lineOf(text, findings.getFirst()));
    }

    @Test
    void reportsALanguageTheDocumentUnsetsInPlaceOfDeclaringIt(@TempDir Path root) {
        assertEquals(List.of(this.undeclared()), this.messages(root, this.document(":lang!:")));
    }

    @Test
    void reportsTheMissingLanguageAtTheTitleOfADocumentThatEndsWithItsHeader(@TempDir Path root) {
        String text = Stream.concat(Stream.of(TITLE), header().stream()).collect(Collectors.joining("\n"));
        List<Finding> findings = new StructureWorkspace(root, this.language).findings(text, DocumentHeader::new);
        assertEquals(List.of(this.undeclared()), findings.stream().map(Finding::message).toList());
        assertEquals(TITLE, lineOf(text, findings.getFirst()));
    }

    @Test
    void reportsEveryLaterDeclarationOfAnAttributeTheHeaderSets(@TempDir Path root) {
        assertEquals(
            List.of(
                this.redeclared("toc"),
                this.redeclared("sectnums"),
                this.redeclared("toclevels"),
                this.redeclared("sectanchors"),
                this.redeclared("idseparator")
            ),
            this.messages(
                root,
                this.document(
                    this.declaration, ":toc!:", ":!sectnums:", ":toclevels: 2", ":sectanchors:", ":IDSEPARATOR: _"
                )
            )
        );
    }

    @Test
    void reportsTheLanguageTheDocumentDeclaresASecondTime(@TempDir Path root) {
        assertEquals(
            List.of(this.redeclared("lang")),
            this.messages(root, this.document(this.declaration, this.declaration))
        );
    }

    @Test
    void reportsAHeaderAttributeWrittenWhereTheLanguageBelongs(@TempDir Path root) {
        assertEquals(
            List.of(this.undeclared(), this.redeclared("toc")),
            this.messages(root, this.document(":toc!:"))
        );
    }

    @Test
    void acceptsLaterDeclarationsOfAttributesTheHeaderDoesNotSet(@TempDir Path root) {
        assertEquals(
            List.of(),
            this.messages(root, this.document(this.declaration, ":experimental:", ":bad-icon: icon:times[]"))
        );
    }

    @Test
    void ignoresHeaderAttributesShownInsideListingsAndCommentBlocks(@TempDir Path root) {
        assertEquals(
            List.of(),
            this.messages(
                root,
                this.document(this.declaration, "----", ":toc!:", "----", BLANK, "////", ":sectnums!:", "////")
            )
        );
    }

    @Test
    void readsTheLanguageDeclarationAsPartOfTheHeaderBeforeThePreamble(@TempDir Path root) {
        StructureWorkspace workspace = new StructureWorkspace(root, this.language);
        assertEquals(
            List.of(List.of(), List.of()),
            List.of(
                workspace.messages(this.document(this.declaration), HtmlPreamble::new),
                workspace.messages(this.document(":lang: xx"), HtmlPreamble::new)
            )
        );
    }

    private List<String> messages(Path root, String text) {
        return new StructureWorkspace(root, this.language).messages(text, DocumentHeader::new);
    }

    private static String lineOf(String text, Finding finding) {
        return text.lines().toList().get(finding.span().startLine() - 1);
    }

    private String undeclared() {
        return WordingCatalog.carried().formatted(StructureMessage.HEADER_LANGUAGE, this.language, this.declaration);
    }

    private String redeclared(String attribute) {
        return WordingCatalog.carried().formatted(StructureMessage.HEADER_REDECLARED, this.language, attribute);
    }

    /*
     * The declarations given are written directly after the header fragment, so the first of them
     * stands where the language declaration belongs. The preamble and a body follow, and the later
     * declarations are written into that body.
     */
    private String document(String... declarations) {
        List<String> given = List.of(declarations);
        List<String> after = given.isEmpty() ? List.of() : given.subList(1, given.size());
        Collection<List<String>> parts = List.of(
            List.of(TITLE),
            header(),
            given.isEmpty() ? List.of() : List.of(given.getFirst()),
            List.of(BLANK),
            fragment("htmlPreamble"),
            List.of(BLANK, ALPHA, BLANK, PROSE, BLANK),
            after,
            List.of(BLANK, PROSE)
        );
        return parts.stream().flatMap(List::stream).collect(Collectors.joining("\n"));
    }

    private static List<String> header() {
        return fragment("header");
    }

    private static List<String> fragment(String key) {
        return new FragmentLines(
            new EffectiveConfiguration(new YamlText("{}").parsed(), new RuleCatalog(), Language.ENGLISH)
        ).of(key);
    }
}
