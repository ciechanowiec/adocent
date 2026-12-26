package eu.ciechanowiec.adocent.cli.project;

import eu.ciechanowiec.adocent.cli.CommandRun;
import java.nio.file.Path;
import lombok.experimental.UtilityClass;

/**
 * A writing project whose one document holds a sentence that exactly one built-in rule objects to, once.
 */
@UtilityClass
public final class ProseProject {

    /**
     * The document the project holds.
     */
    public static final String DOCUMENT = "README.adoc";

    /*
     * One sentence one built-in rule objects to once, and nothing else in the run objects to at all,
     * so every test reads exactly the finding it is about.
     */
    private static final String PROSE = """
        = Title

        The report is not ready.
        """;

    public static CommandRun prepared(Path workspace) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.withoutFragmentRules();
        run.document(DOCUMENT, PROSE);
        return run;
    }
}
