package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

/*
 * The initialization resources are the authority on the controlled files, so these tests read the
 * real resources out of the built classes rather than a copy made for the occasion.
 */
class InitializationResourceTest {

    private static final String SKILL = "/initialization/.agents/skills/guideline-review/SKILL.md";

    private static final int COPIED_RESOURCES = 12;

    @Test
    @SneakyThrows
    void carriesEveryResourceTheLayoutNames(@TempDir Path workspace) {
        ProjectLayout layout = new ProjectLayout();
        List<String> named = Stream.of(layout.controlledFiles(), layout.initializedFiles(), layout.templateFiles())
            .flatMap(List::stream)
            .toList();
        assertTrue(named.stream().allMatch(relative -> copyable(relative, workspace)));
        assertEquals(COPIED_RESOURCES, named.size());
    }

    /*
     * Stored under its own name, a Git attributes or editor configuration file would govern the
     * directory of the adocent sources that carries it, so the JAR holds it under another name and
     * nothing under the initialization directory carries the name itself.
     */
    @Test
    void storesTheFilesThatGovernTheirDirectoryUnderAnotherName() {
        assertTrue(new CarriedResource("/initialization/.gitattributes").textIfCarried().isEmpty());
        assertTrue(new CarriedResource("/initialization/.editorconfig").textIfCarried().isEmpty());
        String attributes = new CarriedResource("/initialization/.gitattributes.asset").text();
        assertTrue(attributes.startsWith("* text=auto eol=lf\n"), attributes);
        assertTrue(attributes.endsWith("\n*.pdf binary\n"), attributes);
    }

    /*
     * An agent discovers a skill by its directory, so a skill stored under its own name would become a
     * skill of the adocent sources themselves rather than only of the project it is written into.
     */
    @Test
    void storesTheSkillFilesUnderAnotherName() {
        assertTrue(new CarriedResource(SKILL).textIfCarried().isEmpty());
        assertTrue(new CarriedResource(SKILL + ".asset").text().startsWith("---\nname: "));
    }

    /*
     * A review starts many subagents and edits the document, so Claude Code and GitHub Copilot may start
     * it only when the writer types its command.
     */
    @Test
    void leavesTheStartOfAReviewInClaudeCodeAndGitHubCopilotToTheWriter() {
        String skill = new CarriedResource(SKILL + ".asset").text();
        String frontmatter = skill.split("---\n", 3)[1];
        assertTrue(frontmatter.contains("\ndisable-model-invocation: true\n"), frontmatter);
    }

    /*
     * Codex reads allow_implicit_invocation from a file beside the skill manifest, and only a plain false
     * there keeps it from starting a review on its own.
     */
    @Test
    void leavesTheStartOfAReviewInCodexToTheWriter() {
        String policy = new CarriedResource(
            "/initialization/.agents/skills/guideline-review/agents/openai.yaml.asset"
        ).text();
        assertEquals("policy:\n  allow_implicit_invocation: false\n", policy);
    }

    /*
     * The template has to pass the fragment rules under the configuration written beside it, so each
     * fragment of that configuration appears in it word for word.
     */
    @Test
    void writesTheReadmeTemplateAroundEveryFragmentOfTheDefaultConfiguration() {
        String template = new CarriedResource("/initialization/README.adoc").text();
        String configuration = new CarriedResource("/initialization/.adocent/adocent.yaml").text();
        List<String> fragments = Stream.of("header", "htmlPreamble", "about", "htmlFooter")
            .map(key -> fragment(configuration, key))
            .toList();
        assertTrue(fragments.stream().allMatch(template::contains), template);
        assertTrue(template.endsWith(fragments.getLast() + "\n"));
    }

    private static String fragment(String configuration, String key) {
        Map<?, ?> parsed = (Map<?, ?>) new Load(LoadSettings.builder().build()).loadFromString(configuration);
        Map<?, ?> document = (Map<?, ?>) Optional.ofNullable(parsed.get("document")).orElseThrow();
        return String.valueOf(document.get(key));
    }

    @Test
    @SneakyThrows
    void reportsAMissingResourceRatherThanWritingNothing(@TempDir Path workspace) {
        InitializationResource absent = new InitializationResource("no/such/resource.txt");
        ProjectRepository repository = new ProjectRepository(workspace);
        SafePath target = repository.required(workspace.resolve("target.txt"));
        assertThrows(FailedRunException.class, () -> absent.copiedTo(repository, target));
    }

    @Test
    @SneakyThrows
    void reportsAFailedWriteRatherThanLeavingAPartialFile(@TempDir Path workspace) {
        InitializationResource resource = new InitializationResource(".adocent/adocent.yaml");
        ProjectRepository repository = new ProjectRepository(workspace);
        Path unreachable = workspace.resolve("absent").resolve("adocent.yaml");
        assertThrows(
            UncheckedIOException.class,
            () -> resource.copiedTo(repository, repository.required(unreachable))
        );
        assertFalse(Files.exists(unreachable));
    }

    @Test
    @SneakyThrows
    void doesNotMatchAPathThatIsNotARegularFile(@TempDir Path workspace) {
        assertFalse(new InitializationResource(".adocent/vocabulary.txt").matches(workspace));
    }

    @Test
    @SneakyThrows
    void matchesOnlyTheBytesItWrote(@TempDir Path workspace) {
        InitializationResource resource = new InitializationResource(".adocent/adocent.yaml");
        Path target = written(workspace, resource, "adocent.yaml");
        assertTrue(resource.matches(target));
        Files.writeString(target, "document: {}\n");
        assertFalse(resource.matches(target));
    }

    @Test
    @SneakyThrows
    void writesTheDefaultConfigurationWithTheFourFragmentsAndAnEmptyRulesMapping(
        @TempDir Path workspace
    ) {
        Path target = written(
            workspace, new InitializationResource(".adocent/adocent.yaml"), "adocent.yaml"
        );
        String written = Files.readString(target);
        assertTrue(written.startsWith("version: " + new JarVersion().reported() + "\n"));
        assertTrue(written.contains("\nguidelines: [en]\n"));
        assertTrue(written.contains("\ndocument:\n"));
        assertTrue(written.contains("\n  header: |-\n"));
        assertTrue(written.contains("\n  htmlPreamble: |-\n"));
        assertTrue(written.contains("\n  about: |-\n"));
        assertTrue(written.contains("\n  htmlFooter: |-\n"));
        assertTrue(written.contains("\nrules: {}\n"));
        assertFalse(written.contains("defaultLanguage"));
        assertFalse(written.contains("languages:"));
        assertFalse(written.contains("== O dokumencie"));
        assertFalse(written.contains("README-guideline-writing.pl.adoc"));
        assertFalse(written.contains("convert:"));
    }

    /*
     * The staged file is written first and moved onto the target afterwards, so a symbolic link
     * waiting under the staged name is what a write out of the repository would travel through. The
     * target itself is untouched and passes every check, which is why the staged path has to be
     * verified on its own rather than trusted for being beside a verified one.
     */
    @Test
    @SneakyThrows
    void refusesToWriteThroughASymbolicLinkWaitingUnderTheStagedName(@TempDir Path workspace) {
        Path elsewhere = Files.createDirectory(workspace.resolve("elsewhere"));
        Path repositoryRoot = Files.createDirectory(workspace.resolve("repository"));
        Files.createSymbolicLink(
            repositoryRoot.resolve("adocent.yaml.adocent-tmp"), elsewhere.resolve("stolen.yaml")
        );
        ProjectRepository repository = new ProjectRepository(repositoryRoot);
        SafePath target = repository.required(repositoryRoot.resolve("adocent.yaml"));
        assertThrows(
            FailedRunException.class,
            () -> new InitializationResource(".adocent/adocent.yaml").copiedTo(repository, target)
        );
        assertFalse(Files.exists(elsewhere.resolve("stolen.yaml")));
    }

    private static boolean copyable(String relative, Path workspace) {
        InitializationResource resource = new InitializationResource(relative);
        return resource.matches(written(workspace, resource, relative.replace('/', '-')));
    }

    /*
     * Writes one resource into the workspace, which stands as the project repository the write has to
     * stay inside, and answers with the path it was written to.
     */
    private static Path written(Path workspace, InitializationResource resource, String name) {
        ProjectRepository repository = new ProjectRepository(workspace);
        SafePath target = repository.required(workspace.resolve(name));
        resource.copiedTo(repository, target);
        return target.value();
    }
}
