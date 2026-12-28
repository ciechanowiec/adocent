package eu.ciechanowiec.adocent.rule.structure.fragment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.host.YamlText;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The defects of a required document fragment that the four fixtures of a rule cannot show.
 *
 * <p>Every rule of the group is given four fixtures and no more, so a rule that a document can break
 * in six ways has the remaining two checked here: a fragment written a second time, a fragment
 * written where it does not belong, a fragment the document breaks off, and a fragment the
 * configuration blanks out. Each fragment is read from the effective configuration rather than
 * written out again, so no copy of one lives in a test.
 */
@ParameterizedClass
@EnumSource(Language.class)
class FragmentDefectTest {

    private static final String TITLE = "= Title";

    private static final String ALPHA = "== Alpha";

    private static final String PROSE = "Body prose.";

    private static final String BLANK = "";

    private static final String HTML_PREAMBLE = "htmlPreamble";

    private static final String BLANKED = """
        document:
          header: ""
          htmlPreamble: ""
          about: ""
          htmlFooter: ""
        """;

    private final Language language;

    private final String unseparated;

    FragmentDefectTest(Language language) {
        this.language = language;
        this.unseparated = WordingCatalog.carried().text(StructureMessage.PREAMBLE_SEPARATION, language);
    }

    @Test
    void raisesNothingOverAFragmentTheConfigurationBlanksOut(@TempDir Path root) {
        StructureWorkspace workspace = new StructureWorkspace(root, this.language);
        String document = document(List.of(List.of(TITLE, BLANK, ALPHA, BLANK, PROSE)));
        assertEquals(
            List.of(List.of(), List.of(), List.of(), List.of()),
            List.of(
                workspace.messages(BLANKED, document, DocumentHeader::new),
                workspace.messages(BLANKED, document, HtmlPreamble::new),
                workspace.messages(BLANKED, document, AboutSection::new),
                workspace.messages(BLANKED, document, HtmlFooter::new)
            )
        );
    }

    @Test
    void reportsAFooterTheDocumentWritesASecondTime(@TempDir Path root) {
        List<String> footer = fragment("htmlFooter");
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_REPEATED, this.language, "htmlFooter")
            ),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(
                        List.of(TITLE, BLANK, ALPHA, BLANK), footer,
                        List.of(BLANK, PROSE, BLANK), footer
                    )
                ),
                HtmlFooter::new
            )
        );
    }

    @Test
    void reportsAFooterTheDocumentWritesWhereItDoesNotBelong(@TempDir Path root) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_MISPLACED, this.language, "htmlFooter")
            ),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(
                        List.of(TITLE, BLANK, ALPHA, BLANK),
                        fragment("htmlFooter"),
                        List.of(BLANK, PROSE)
                    )
                ),
                HtmlFooter::new
            )
        );
    }

    @Test
    void reportsAPreambleTheDocumentBreaksOffAsMissing(@TempDir Path root) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_MISSING, this.language, HTML_PREAMBLE)
            ),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(List.of(TITLE, BLANK), fragment(HTML_PREAMBLE).subList(0, 2))
                ),
                HtmlPreamble::new
            )
        );
    }

    @Test
    void reportsAPreambleMissingFromADocumentThatWritesNoBody(@TempDir Path root) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_MISSING, this.language, HTML_PREAMBLE)
            ),
            new StructureWorkspace(root, this.language).messages(
                document(List.of(List.of(TITLE, ":toc: left"))), HtmlPreamble::new
            )
        );
    }

    @Test
    void reportsAPreambleJoinedToTheDocumentHeader(@TempDir Path root) {
        assertEquals(
            List.of(this.unseparated),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(
                        List.of(
                            TITLE,
                            ":toc: left",
                            "ifndef::env-github[:not-env-github:]"
                        ),
                        fragment(HTML_PREAMBLE),
                        List.of(BLANK, ALPHA, BLANK, PROSE)
                    )
                ),
                HtmlPreamble::new
            )
        );
    }

    @Test
    void reportsAPreambleJoinedToTheFollowingSource(@TempDir Path root) {
        assertEquals(
            List.of(this.unseparated),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(
                        List.of(TITLE, ":toc: left", BLANK),
                        fragment(HTML_PREAMBLE),
                        List.of(ALPHA, BLANK, PROSE)
                    )
                ),
                HtmlPreamble::new
            )
        );
    }

    @Test
    void reportsAPreambleAfterAnExtraHeaderDeclaration(@TempDir Path root) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_MISPLACED, this.language, HTML_PREAMBLE)
            ),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(
                        List.of(TITLE),
                        fragment("header"),
                        List.of("ifndef::env-github[:not-env-github:]", BLANK),
                        fragment(HTML_PREAMBLE),
                        List.of(BLANK, ALPHA, BLANK, PROSE)
                    )
                ),
                HtmlPreamble::new
            )
        );
    }

    @Test
    void reportsAnAboutSectionTheDocumentWritesASecondTime(@TempDir Path root) {
        List<String> about = fragment("about");
        assertEquals(
            List.of(WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_REPEATED, this.language, "about")),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(
                        List.of(TITLE, BLANK, ALPHA, BLANK, PROSE, BLANK), about,
                        List.of(BLANK), about
                    )
                ),
                AboutSection::new
            )
        );
    }

    @Test
    void reportsAnAboutSectionTheDocumentDoesNotClose(@TempDir Path root) {
        assertEquals(
            List.of(WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_MISPLACED, this.language, "about")),
            new StructureWorkspace(root, this.language).messages(
                document(
                    List.of(
                        List.of(TITLE, BLANK, ALPHA, BLANK),
                        fragment("about"),
                        List.of(BLANK, "== Beta", BLANK, PROSE)
                    )
                ),
                AboutSection::new
            )
        );
    }

    /*
     * The included section stands on the line number of its file that the bibliography has in the document.
     */
    @SneakyThrows
    @Test
    void reportsAnAboutSectionAnIncludedSectionFollows(@TempDir Path root) {
        List<String> before = Stream.of(
            List.of(TITLE, BLANK, ALPHA, BLANK, PROSE, BLANK), fragment("about"),
            List.of(BLANK, "include::part.adoc[]", BLANK, "[[sources]]")
        ).flatMap(List::stream).toList();
        Files.writeString(root.resolve("part.adoc"), "\n".repeat(before.size()) + "== Beta\n\n" + PROSE + "\n");
        assertEquals(
            List.of(WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_MISPLACED, this.language, "about")),
            new StructureWorkspace(root, this.language).messages(
                document(List.of(before, List.of("== Sources", BLANK, PROSE))), AboutSection::new
            )
        );
    }

    private static String document(Collection<List<String>> parts) {
        return parts.stream().flatMap(List::stream).collect(Collectors.joining("\n"));
    }

    private static List<String> fragment(String key) {
        return new FragmentLines(
            new EffectiveConfiguration(
                new YamlText("{}").parsed(), new RuleCatalog(), Language.ENGLISH
            )
        ).of(key);
    }
}
