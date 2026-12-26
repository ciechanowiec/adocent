package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

@ParameterizedClass
@EnumSource(Language.class)
class ReferenceCodeBoundaryTest {

    private static final String SEPARATED_CODE = """
        = Title

        Opening `word.

        ----
        example
        ----

        See xref:#missing[the \
        target].

        Closing word` text.
        """;

    private final Language language;

    ReferenceCodeBoundaryTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @MethodSource("contexts")
    @SneakyThrows
    void shieldsOnlyNativeCodeInsideItsOwnSourceContext(String written, boolean live, @TempDir Path root) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, written);
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), this.language).parsed();
        int expected = live ? 1 : 0;
        assertEquals(expected, document.document().markup().references().size());
        List<Finding> findings = new XrefTargets().findings(document);
        assertEquals(expected, findings.size());
        if (live) {
            int offset = written.indexOf("xref:");
            String before = written.substring(0, offset);
            assertEquals(
                1 + before.chars().filter(character -> character == '\n').count(), findings.getFirst().span()
                    .startLine()
            );
            assertEquals(offset - before.lastIndexOf('\n'), findings.getFirst().span().startColumn());
        }
    }

    private static Stream<Arguments> contexts() {
        return Stream.of(
            Arguments.of("= Title\n\nSee a\\``xref:#missing[the target]`` now.\n", true),
            Arguments.of("= Title\n\nSee \\\\``xref:#missing[the target]`` now.\n", true),
            Arguments.of("= Title\n\nSee \\``xref:#missing[the target]`` now.\n", false),
            Arguments.of("= Title\n\nSee \\``literal`` xref:#missing[the target] ``other``.\n", true),
            Arguments.of("= Title\n\nSee \\`literal.`; xref:#missing[the target] `other`.\n", true),
            Arguments.of("= Title\n\nOpening `word.\n\nSee xref:#missing[the target].\n\nClosing word` text.\n", true),
            Arguments.of(
                "= Title\n\n* Opening `word.\n* See xref:#missing[the target].\n* Closing word` text.\n", true
            ),
            Arguments.of(
                """
                    = Title

                    [cols="1,1,1"]
                    |===
                    |Opening `word. |See xref:#missing[the target]. \
                    |Closing word` text.
                    |===
                    """,
                true
            ),
            Arguments.of("= Title\n\na`b xref:#missing[the target] c`d\n", true),
            Arguments.of("= Title\n\nSee `xref:#missing[the target]` now.\n", false),
            Arguments.of("= Title\n\nUse `@` here. See xref:#missing[the target] and `x`.\n", true),
            Arguments.of("= Title\n\nSee ``xref:#missing[the target]`` now.\n", false),
            Arguments.of("= Title\n\nSee `the\nxref:#missing[the target]` now.\n", false),
            Arguments.of("= Title\n\nSee \\`xref:#missing[the target]` now.\n", true),
            Arguments.of(
                "= Title\n\n* Opening `word.\n* See `xref:#missing[the target]` now.\n* Closing word` text.\n", false
            ),
            Arguments.of(SEPARATED_CODE, true)
        );
    }
}
