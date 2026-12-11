package eu.ciechanowiec.adocent.cli.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.cli.CommandRun;
import eu.ciechanowiec.adocent.cli.project.ArchivedSourceProject;
import eu.ciechanowiec.adocent.cli.project.LintAnswer;
import eu.ciechanowiec.adocent.cli.project.SentenceProject;
import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.NativeVisual;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Author-writable parser attributes cannot erase an actual authored alternative in the default verdict.
 */
class ImageAltProvenanceCommandTest {

    private static final String ENGLISH = "en";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"Map of the gate", "unrelated marker"})
    @SneakyThrows
    void preservesNonemptyAltWithEitherMarkerValueAndRestoresTheControl(String marker) {
        String original = "image::gate.svg[alt=\"Map of the gate\"]";
        CommandRun run = this.prepared(original);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Path file = this.root.resolve("bibliography/entry.adoc");
        String saved = Files.readString(file);
        String changed = "image::gate.svg[alt=\"Map of the gate\",default-alt=\"" + marker + "\"]";
        Files.writeString(file, saved.replace(original, changed));
        SentenceProject.configured(run, ENGLISH, changed);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
        Files.writeString(file, saved);
        SentenceProject.configured(run, ENGLISH, original);
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    @Test
    void leavesUnsupportedProvenanceUnassessedInTheDefaultVerdict() {
        String body = ":fields: title=\"Gate\"\n\nimage::gate.svg[{fields},default-alt=\"marker\"]";
        CommandRun run = this.prepared(body);
        ProjectRepository repository = new ProjectRepository(this.root);
        List<NativeVisual> visuals = new DocumentParse(
            repository, repository.required(this.root.resolve(ArchivedSourceProject.document(ENGLISH))),
            Language.ENGLISH
        ).parsed().facts().structure().references().visuals();
        assertEquals(1, visuals.size());
        assertFalse(visuals.getFirst().image().orElseThrow().assessed());
        assertEquals(List.of(), LintAnswer.findings(run, ENGLISH));
    }

    private CommandRun prepared(String body) {
        CommandRun run = SentenceProject.prepared(this.root, ENGLISH, body);
        run.document(
            Path.of(ArchivedSourceProject.document(ENGLISH)).resolveSibling("gate.svg").toString(),
            "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"1\" height=\"1\"/>"
        );
        return run;
    }
}
