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
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass
@EnumSource(Language.class)
class ReferenceDisplayTest {

    private static final String TARGET = "\n\n[[target]]\n== Payment Dates, Fees\n";

    private final Language language;

    ReferenceDisplayTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"\"Payment Dates, Fees\"", "\"Payment Dates, Fees\",role=jump", "role=jump",
            "'Payment Dates, Fees',role=jump"}
    )
    void qualifiesTheFullDisplayedTitleWithAndWithoutNativeOptions(String body, @TempDir Path root) {
        assertEquals(
            List.of(), new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    (this.language == Language.ENGLISH ? "See the section " : "Zobacz sekcję ") + "xref:#target[" + body
                        + "]." + TARGET
                )
            )
        );
        List<Finding> missing = new SectionReferenceQualifier().findings(
            parsed(
                root,
                "See xref:#target[" + body + "]." + TARGET
            )
        );
        assertEquals(1, missing.size(), body);
        assertEquals(3, missing.getFirst().span().startLine());
        assertEquals(5, missing.getFirst().span().startColumn());
    }

    @Test
    void leavesAngleLabelsContainingEqualsSignsAsLiteralWording(@TempDir Path root) {
        assertEquals(
            List.of(), new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    "See <<target,role=jump>>." + TARGET
                )
            )
        );
        assertEquals(
            List.of(), new ReferenceLocality().findings(
                parsed(
                    root,
                    "[[term]]A defined term.\n\nSee <<term,above,role=jump>>."
                )
            )
        );
        assertEquals(
            1, new ReferenceLocality().findings(
                parsed(
                    root,
                    "[[term]]A defined term.\n\nSee <<term,above>>."
                )
            ).size()
        );
    }

    @Test
    void keepsTheNativeFirstPositionalTextDistinctFromOtherArguments(@TempDir Path root) {
        assertEquals(
            List.of(), new SectionReferenceQualifier().findings(
                parsed(
                    root,
                    "See xref:#target[Payment Dates, Fees,role=jump]." + TARGET
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"&#32;", "&nbsp;", "&#160;", "\"&#32;\",role=jump", "\"\",role=jump"})
    void rejectsDisplayTextContainingOnlyWhitespaceOrAnExplicitEmptyValue(String body, @TempDir Path root) {
        List<Finding> findings = new AnchorReferenceText().findings(
            parsed(
                root,
                "See xref:#target[" + body + "]." + TARGET
            )
        );
        assertEquals(1, findings.size(), body);
        assertEquals(3, findings.getFirst().span().startLine());
        assertEquals(5, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "role=jump", "&#65;", "\"\"", "the schedule,role=jump"})
    void preservesAutomaticSectionTitlesAndNonblankSuppliedText(String body, @TempDir Path root) {
        assertEquals(
            List.of(), new AnchorReferenceText().findings(
                parsed(
                    root,
                    "See xref:#target[" + body + "]." + TARGET
                )
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "role=jump"})
    void requiresSuppliedTextForANonsectionEvenWhenOptionsExist(String body, @TempDir Path root) {
        assertEquals(
            1, new AnchorReferenceText().findings(
                parsed(
                    root,
                    "[[term]]A defined term.\n\nSee xref:#term[" + body + "]."
                )
            ).size()
        );
    }

    @SneakyThrows
    private ParsedDocument parsed(Path root, String body) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
