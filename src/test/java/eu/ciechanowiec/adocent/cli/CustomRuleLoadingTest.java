package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The shape a custom rule file has to have, asked about through what a run does when it does not.
 * Every one of these compiles, so what is being observed is the loading rather than the compilation.
 */
class CustomRuleLoadingTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String RULE = "Shaped";

    private static final String IMPORTS = """
        import eu.ciechanowiec.adocent.api.Document;
        import eu.ciechanowiec.adocent.api.Finding;
        import eu.ciechanowiec.adocent.api.Language;
        import eu.ciechanowiec.adocent.api.Rule;
        import eu.ciechanowiec.adocent.api.RuleDescriptor;
        import eu.ciechanowiec.adocent.api.RuleId;
        import java.util.List;
        import java.util.Set;
        """;

    @Test
    void endsWithoutFinishingWhenTheClassIsNotNamedAfterItsFile(@TempDir Path workspace) {
        assertRefused(workspace, declaring("public final class Renamed", "Shaped"), "Shaped");
    }

    @Test
    void endsWithoutFinishingWhenTheClassImplementsNoRule(@TempDir Path workspace) {
        Outcome outcome = performed(
            workspace,
            IMPORTS + "%npublic final class %s {%n}%n".formatted(RULE)
        );
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains("does not implement"), outcome.diagnostics());
    }

    @Test
    void endsWithoutFinishingWhenTheClassIsNotPublic(@TempDir Path workspace) {
        assertRefused(workspace, declaring("final class Shaped", RULE), "public and final");
    }

    @Test
    void endsWithoutFinishingWhenTheClassIsNotFinal(@TempDir Path workspace) {
        assertRefused(workspace, declaring("public class Shaped", RULE), "public and final");
    }

    @Test
    void endsWithoutFinishingWhenTheConstructorThrows(@TempDir Path workspace) {
        assertRefused(
            workspace,
            IMPORTS + """

                public final class Shaped implements Rule {

                    public Shaped() {
                        throw new IllegalStateException("unbuildable rule");
                    }

                    @Override
                    public RuleDescriptor descriptor() {
                        return new RuleDescriptor(
                            RuleId.of("Project", "Shaped"),
                            Set.of(Language.ENGLISH),
                            "Flags nothing.",
                            "Nothing is wrong.",
                            "nothing"
                        );
                    }

                    @Override
                    public List<Finding> check(Document document) {
                        return List.of();
                    }
                }
                """,
            "unbuildable rule"
        );
    }

    @Test
    void endsWithoutFinishingWhenTheOnlyConstructorTakesAnArgument(@TempDir Path workspace) {
        assertRefused(
            workspace,
            declaring("public final class Shaped", RULE).replaceFirst(
                "implements Rule \\{",
                "implements Rule {%n%n    public Shaped(String named) {%n    }%n".formatted()
            ),
            "no public constructor taking no argument"
        );
    }

    @Test
    void endsWithoutFinishingWhenTheRuleIdIsNotWrittenTheWayACustomRuleIdIs(@TempDir Path workspace) {
        assertRefused(
            workspace,
            declaring("public final class Shaped", RULE)
                .replace("RuleId.of(\"Project\", \"Shaped\")", "new RuleId(\"Project\", \"shaped rule\")"),
            "Project.<PascalCaseName>"
        );
    }

    private static void assertRefused(Path workspace, CharSequence source, CharSequence stated) {
        Outcome outcome = performed(workspace, source);
        assertEquals(ExitCode.FAILED, outcome.code());
        assertTrue(outcome.diagnostics().contains(stated), outcome.diagnostics());
    }

    private static Outcome performed(Path workspace, CharSequence source) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.document(DOCUMENT, "= Title\n\nA sentence stands here.\n");
        run.rule(RULE, source);
        return run.perform("lint", DOCUMENT);
    }

    private static String declaring(String header, String named) {
        return IMPORTS + """

            %s implements Rule {

                @Override
                public RuleDescriptor descriptor() {
                    return new RuleDescriptor(
                        RuleId.of("Project", "%s"),
                        Set.of(Language.ENGLISH),
                        "Flags nothing.",
                        "Nothing is wrong.",
                        "nothing"
                    );
                }

                @Override
                public List<Finding> check(Document document) {
                    return List.of();
                }
            }
            """.formatted(header, named);
    }
}
