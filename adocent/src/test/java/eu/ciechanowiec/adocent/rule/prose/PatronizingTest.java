package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.prose.fluff.Patronizing;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PatronizingTest {

    private static final char NO_BREAK = 0xA0;

    private static final Path INPUT = Path.of("README.adoc");

    private static final int ACTIVITY_LABEL_START = 25;

    private static final int ACTIVITY_LABEL_END = 39;

    private static final int AUTHORED_LINE = 13;

    private static final int SIMPLE_END = 11;

    @ParameterizedTest
    @ValueSource(strings = {"easy", "simple", "straightforward", "trivial", "effortless"})
    void reportsOnlyAffirmativeReaderCompletionAndRestoresItsFinding(String label, @TempDir Path root) {
        String wording = "It's " + label + " for you to complete the task.";
        List<Finding> original = found(root, wording);
        assertEquals(1, original.size());
        assertEquals(new SourceSpan(INPUT, 3, 6, 3, 5 + label.length()), original.getFirst().span());
        assertTrue(original.getFirst().message().startsWith("'" + label + "'"));
        assertEquals(original, found(root, wording.replace(' ', NO_BREAK)));
        assertEquals(List.of(), found(root, wording.replace("It's", "It's not")));
        assertEquals(List.of(), found(root, wording.replace("It's", "Is it").replace('.', '?')));
        assertEquals(List.of(), found(root, wording.replace(" for you", " in structure for you")));
        assertEquals(original, found(root, wording));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "It is easy for you to finish this task.|easy", "Your task is simple for you to perform.|simple",
            "This task is straightforward for you to finish.|straightforward",
            "The task is trivial for you to complete.|trivial",
            "It's effortless for you to perform your task.|effortless",
            "It's _simple_ for you to complete the task.|simple", "It's **easy** for you to complete the task.|easy",
            "It's *trivial* for you to complete the task.|trivial",
            "It's __simple__ for you to complete the task.|simple",
            "It's easy for you to complete the task!|easy"
        }
    )
    void retainsCompletionVariantsAndTheExactEmphasizedAdjective(String wording, String label, @TempDir Path root) {
        List<Finding> findings = found(root, wording);
        int start = wording.indexOf(label) + 1;
        assertEquals(1, findings.size());
        assertEquals(
            new SourceSpan(INPUT, 3, start, 3, start + label.length() - 1),
            findings.getFirst().span()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Returning the parcel is straightforward - just follow the simple process.",
            "Shipping the goods is effortless - follow the steps.",
            "Mapping the circle is straightforward - simply follow the instructions.",
            "Loading a truck is easy - merely follow the process.",
            "Opening your account is _straightforward_ - follow the steps."
        }
    )
    void requiresAnAffirmativeActivityAndACompleteInstruction(String wording, @TempDir Path root) {
        List<Finding> findings = found(root, wording);
        assertEquals(1, findings.size());
        assertEquals(findings, found(root, wording.replace(' ', NO_BREAK)));
        assertEquals(List.of(), found(root, wording.replace(" is ", " is not ")));
        assertEquals(List.of(), found(root, wording.replace('.', '?')));
        assertEquals(List.of(), found(root, wording.replace(" - ", " in structure - ")));
        assertEquals(List.of(), found(root, wording.replace("follow", "do not follow")));
        assertEquals(List.of(), found(root, wording.replace(".", " if possible.")));
        assertEquals(findings, found(root, wording));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Simple interest is charged daily.", "The region is simply connected.", "The task is simple.",
            "The process is simple.", "A simple task accepts one value.", "Moving the limb is painless.",
            "It's painless for you to complete the task.", "The nurse just left.", "Just file the report.",
            "Simply file the report.", "Merely file the report.",
            "The task requires no effort. Just file the report.", "It is obvious how you can complete the task.",
            "Returning the parcel is straightforward.", "Mapping the circle is simple - follow the steps.",
            "Braiding the strands is trivial - follow the instructions.",
            "The running process is simple.", "The shooting star is straightforward - follow the steps.",
            "Morning the parcel is straightforward - follow the steps.",
            "Returning the swiftly is straightforward - follow the steps.",
            "If it's simple for you to complete the task, continue.",
            "The guide says it's simple for you to complete the task.",
            "It's simple for you to complete the task, according to the guide.",
            "It's simple for you to complete the task or it may fail.",
            "It's simple for you to complete the task, isn't it?", "It's simple for you to complete the task...",
            "It's simple for you to complete the task", "It's _simple* for you to complete the task.",
            "It's `not` simple for you to complete the task.", "It's simple for you to complete `the task`.",
            "\"It's simple for you to complete the task.\"", "It's simple for you to complete the task; continue."
        }
    )
    void preservesTechnicalAndUnestablishedMeaningsAndWholeSentenceScope(String wording, @TempDir Path root) {
        assertEquals(List.of(), found(root, wording));
    }

    @Test
    void recognizesTheSuppliedActivityWithoutInferringItsProcessOrMinimizer(@TempDir Path root) {
        List<Finding> findings = found(
            root,
            "Returning the parcel is straightforward - just follow the simple process. "
                + "Place the return form inside the parcel, attach the prepaid label, "
                + "and take the parcel to a collection point."
        );
        assertEquals(1, findings.size());
        assertEquals(new SourceSpan(INPUT, 3, ACTIVITY_LABEL_START, 3, ACTIVITY_LABEL_END), findings.getFirst().span());
    }

    @Test
    void keepsAuthoredOccurrenceBesideQuotedAndCodeOccurrences(@TempDir Path root) {
        String claim = "It's simple for you to complete the task.";
        List<Finding> findings = found(
            root,
            "[quote]\n____\n" + claim + "\n____\n\n[source,text]\n----\n" + claim
                + "\n----\n\n" + claim
        );
        assertEquals(1, findings.size());
        assertEquals(new SourceSpan(INPUT, AUTHORED_LINE, 6, AUTHORED_LINE, SIMPLE_END), findings.getFirst().span());
    }

    @Test
    void protectsTheDeclaredItalicTitleWithoutHidingAnOrdinaryLabel(@TempDir Path root) {
        ParsedDocument document = parsed(
            root,
            """
                It's _simple_ for you to complete the task.

                It's simple for you to complete the task.

                == Sources

                . [[record,Record]]_Record_
                [horizontal.source-fields]
                Title:: simple
                Type:: Report
                """
        );
        assertEquals(
            "simple", document.document().markup().bibliography().getFirst().fields().get(CommonField.TITLE)
        );
        List<Finding> findings = new Patronizing().findings(document);
        assertEquals(1, findings.size());
        assertEquals(new SourceSpan(INPUT, 5, 6, 5, SIMPLE_END), findings.getFirst().span());
    }

    @Test
    void protectsTheCompleteProjectNameBesideTheSameOrdinaryLabel(@TempDir Path root) {
        ParsedDocument document = parsed(
            root,
            "It's Easy for You to complete the task.\n\nIt's easy for you to complete the task."
        );
        assertEquals(2, new Patronizing().findings(document).size());
        List<Finding> findings = new ProseChecks(new Vocabulary(Set.of("Easy for You"))).all().stream()
            .filter(check -> check.id().equals(new Patronizing().id()))
            .flatMap(check -> check.findings(document).stream()).toList();
        assertEquals(1, findings.size());
        assertEquals(new SourceSpan(INPUT, 5, 6, 5, 9), findings.getFirst().span());
    }

    private static List<Finding> found(Path root, String wording) {
        ParsedDocument document = parsed(root, wording);
        return new ProseChecks(new Vocabulary(Set.of())).all().stream()
            .filter(check -> check.id().equals(new Patronizing().id()))
            .flatMap(check -> check.findings(document).stream()).toList();
    }

    @SneakyThrows
    static ParsedDocument parsed(Path root, String wording) {
        Path input = root.resolve(INPUT);
        Files.writeString(input, "= Title\n\n" + wording + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
