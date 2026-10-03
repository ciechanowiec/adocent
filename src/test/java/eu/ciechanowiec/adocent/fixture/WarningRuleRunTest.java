package eu.ciechanowiec.adocent.fixture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import eu.ciechanowiec.adocent.cli.Adocent;
import eu.ciechanowiec.adocent.cli.ConsoleStreams;
import eu.ciechanowiec.adocent.cli.ExitCode;
import eu.ciechanowiec.adocent.container.ContainerBoundary;
import eu.ciechanowiec.adocent.container.RuntimeImageReference;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.JarVersion;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCatalog;
import eu.ciechanowiec.adocent.languagetool.LanguageToolRule;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.registry.RuleCatalog;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Every rule the registry declares a warning, run the way the command runs it.
 *
 * <p>A warning says two things at once, and only one of them can be read over the check alone. That
 * the finding is written as a warning is read from the output, and that a document carrying nothing
 * worse than warnings still ends the run successfully is decided by the command rather than by the
 * check, so it can only be read over a real run. Both are read here, over the failing fixture of the
 * rule, which is the document that rule was written to object to.
 *
 * <p>Every other rule is turned off for the run, because the fixture is a small document written to
 * exercise one check and the rest of the registry objects to it for reasons this reading is not
 * about. One of those objections would be an error, and an error would decide the exit code by
 * itself.
 */
class WarningRuleRunTest {

    private static final String FAILING = "failing";

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    private static final String OPENING = "version: " + new JarVersion().reported() + "\nrules:\n";

    private static final String SILENCED = ": off\n";

    private static final String INDENT = "  ";

    private static final String CATEGORY = "LanguageTool.category.";

    /*
     * The fixture is linted where linting happens, which is inside the runtime image. The copy of
     * adocent this test runs carries no image reference, exactly as the copy the image carries does
     * not, so the run performs the command rather than handing it to a Docker daemon.
     */
    private static final ContainerBoundary IN_IMAGE = new ContainerBoundary(
        new RuntimeImageReference("/container/no-such-reference.txt")
    );

    @ParameterizedTest
    @MethodSource("warned")
    void writesAWarningAndStillEndsTheRunAsCompleted(RuleFixture fixture, @TempDir Path workspace) {
        ByteArrayOutputStream produced = new ByteArrayOutputStream();
        ByteArrayOutputStream reported = new ByteArrayOutputStream();
        ExitCode code = new Adocent(streams(produced, reported), workspace, IN_IMAGE, IsolatedAccount.configured())
            .execute("lint", staged(fixture, workspace), "--json");
        String written = produced.toString(StandardCharsets.UTF_8);
        assertEquals(ExitCode.COMPLETED, code, written + reported.toString(StandardCharsets.UTF_8));
        JsonNode findings = new ObjectMapper().readTree(written).required("findings");
        assertNotEquals(0, findings.size(), written);
        findings.forEach(finding -> asserted(fixture.rule().toString(), finding));
    }

    /*
     * Each reading of the finding is named before it is asked for its wording, so that the finding
     * is read as the tree of a document rather than as the tree of anything at all.
     */
    private static void asserted(String rule, JsonNode finding) {
        JsonNode named = finding.get("rule");
        JsonNode graded = finding.get("severity");
        assertEquals(rule, named.asString());
        assertEquals(Severity.WARNING.label(), graded.asString());
    }

    private static ConsoleStreams streams(ByteArrayOutputStream produced, ByteArrayOutputStream reported) {
        return new ConsoleStreams(
            new PrintStream(produced, true, StandardCharsets.UTF_8),
            new PrintStream(reported, true, StandardCharsets.UTF_8),
            false
        );
    }

    /*
     * The workspace is made a project the way the fixture asks for it: a Git repository is created
     * first, because the lint preflight reads the ignore rules from Git, then the project is
     * initialized as the command initializes one, and the fixture that asks for a committed state
     * commits over that repository afterwards.
     */
    @SneakyThrows
    private static String staged(RuleFixture fixture, Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        initialized(workspace);
        Path file = workspace.resolve(fixture.source().getFileName().toString());
        Files.copy(fixture.source(), file);
        String written = Files.readString(file);
        new FixtureAssets(workspace).staged(written);
        new FixtureGit(workspace).staged(written, file);
        Files.writeString(workspace.resolve(CONFIGURATION), only(fixture.rule()));
        return file.getFileName().toString();
    }

    private static void initialized(Path workspace) {
        new Adocent(
            streams(new ByteArrayOutputStream(), new ByteArrayOutputStream()), workspace, IN_IMAGE,
            IsolatedAccount.configured()
        )
            .execute("init");
    }

    /*
     * Every rule but the one under reading is switched off, and the rules LanguageTool contributes
     * are switched off by category, because they are named by the pinned engine rather than by the
     * catalog and a small fixture trips its spelling rules over the very words the rule is about.
     */
    private static String only(RuleId target) {
        return Stream.concat(remaining(target), categories())
            .map(name -> INDENT + name + SILENCED)
            .collect(Collectors.joining("", OPENING, ""));
    }

    private static Stream<String> remaining(RuleId target) {
        return new RuleCatalog().rules()
            .stream()
            .map(BuiltInRule::id)
            .filter(rule -> !rule.equals(target))
            .map(RuleId::toString);
    }

    private static Stream<String> categories() {
        return Arrays.stream(Language.values())
            .map(LanguageToolCatalog::new)
            .flatMap(catalog -> catalog.rules().stream())
            .map(LanguageToolRule::category)
            .distinct()
            .map(CATEGORY::concat);
    }

    private static List<RuleFixture> warned() {
        return new RuleCatalog().rules()
            .stream()
            .filter(rule -> rule.severity() == Severity.WARNING)
            .map(BuiltInRule::id)
            .flatMap(rule -> failing(rule).stream())
            .toList();
    }

    private static List<RuleFixture> failing(RuleId rule) {
        return RuleFixture.all(rule.group())
            .stream()
            .filter(fixture -> fixture.ruleName().equals(rule.name()))
            .filter(fixture -> FAILING.equals(fixture.kind()))
            .toList();
    }
}
