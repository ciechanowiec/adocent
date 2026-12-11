package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.inline.AnchorText;
import eu.ciechanowiec.adocent.document.wording.SpanText;
import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The rendered sentence retains its grammatical context and maps retained matches back to source.
 */
class PrepositionalToTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "TO_NON_BASE");

    private static final int PROSE_LINE = 3;

    private static final String NOUN_SENTENCE = "Admission is limited to guests with reservations.";

    private static final String DEFINITIONS = "\n\n[[guests,guests]]A _guest_ holds a ticket.\n";

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Decide what should happen to forms already filed.",
            "The librarian must decide what happens to books already borrowed.",
            "Decide what happened to forms already filed.",
            "Decide what happens to requests already approved.",
            "Decide what happens to _files_ already saved."
        }
    )
    void acceptsTheNounAffectedByWhatHappens(String prose, @TempDir Path root) {
        assertEquals(0, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The clerk wants to files the report.",
            "The clerk happens to files the report.",
            "The clerk happens to books already borrowed.",
            "Decide who happens to books already borrowed.",
            "The clerk needs to files already saved.",
            "The clerk tries to books already borrowed."
        }
    )
    void retainsInfinitivesIncludingTheOtherSenseOfHappen(String prose, @TempDir Path root) {
        assertEquals(1, new EnglishFindings(root, RULE).count(prose));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "guests", "_guests_", "__guests__", "https://example.org/visitors[guests]",
            "link:visitors.html[guests]", "xref:#guests[guests]", "xref:#guests[]", "<<guests,guests>>"
        }
    )
    void preservesTheCompleteSentenceShownToLanguageTool(String noun, @TempDir Path root) {
        ParsedDocument parsed = parsed(root, "Admission is limited to " + noun + " with reservations.");
        Sentence sentence = parsed.document().body().paragraphs().getFirst().sentences().getFirst();
        WordedSpan wording = WordedSpan.of(parsed);
        SentenceReadings readings = new SentenceReadings(
            new SpanText(parsed.document().source()), wording, wording, AnchorText.of(parsed.document())
        );
        assertEquals(NOUN_SENTENCE, readings.naming(sentence).shown());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The clerk wants to _files_ the report.|files|file",
            "The clerk needs to _attaches_ a label.|attaches|attach",
            "The assistant tries to https://example.org/action[processes] the order.|processes|process",
            "The coordinator plans to xref:#guests[reviews] the request.|reviews|review"
        }
    )
    void preservesTheMarkedErrorSpanAndReplacement(String prose, String marked, String base, @TempDir Path root) {
        String written = NOUN_SENTENCE + " " + prose;
        List<Finding> findings = new LanguageToolCheck(parsed(root, written), new Vocabulary(Set.of())).raised()
            .stream().filter(finding -> "TO_NON_BASE".equals(finding.rule().name()))
            .map(LanguageToolFinding::finding).toList();
        assertEquals(1, findings.size());
        Finding finding = findings.getFirst();
        int start = written.indexOf(marked) + 1;
        assertEquals(
            new SourceSpan(Path.of("sample.adoc"), PROSE_LINE, start, PROSE_LINE, start + marked.length() - 1),
            finding.span()
        );
        assertEquals(Optional.of(base), finding.replacement());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String prose) {
        Path input = root.resolve("sample.adoc");
        Files.writeString(input, "= Synthetic Sample\n\n" + prose + DEFINITIONS);
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
