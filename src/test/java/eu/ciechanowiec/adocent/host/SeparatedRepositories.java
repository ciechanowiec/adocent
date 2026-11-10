package eu.ciechanowiec.adocent.host;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * Real Git repositories whose Git data lies outside their work tree, made for tests.
 *
 * <p>A linked worktree and a submodule are the two everyday forms of such a repository, and both are
 * made by Git itself under the isolated test account, so what a test reads is the layout Git writes
 * rather than a reading of it.
 */
@UtilityClass
public final class SeparatedRepositories {

    /**
     * The name of the linked worktree and of its branch.
     */
    public static final String WORKTREE = "draft";

    /**
     * The name of the submodule.
     */
    public static final String SUBMODULE = "chapters";

    private static final String FAILURE = "Preparing the test repository failed";

    private static final String DOCUMENT = "README.adoc";

    /**
     * Makes a repository with one commit and a linked worktree of it beside the main one.
     *
     * @param workspace the directory both work trees are made in
     * @return the root of the linked worktree
     */
    public static Path worktree(Path workspace) {
        Path main = committed(workspace.resolve("main"));
        Path linked = workspace.resolve(WORKTREE);
        git(main, List.of("worktree", "add", "--quiet", "-b", WORKTREE, linked.toString()));
        return linked;
    }

    /**
     * Makes a repository with one commit holding another one as a submodule.
     *
     * @param workspace the directory both repositories are made in
     * @return the root of the submodule inside the work tree of the superproject
     */
    public static Path submodule(Path workspace) {
        Path included = committed(workspace.resolve("included"));
        Path superproject = committed(workspace.resolve("superproject"));
        git(
            superproject,
            List.of("-c", "protocol.file.allow=always", "submodule", "add", "--quiet", included.toString(), SUBMODULE)
        );
        return superproject.resolve(SUBMODULE);
    }

    /**
     * Records every file of a work tree in a new commit.
     *
     * @param root    the root of the work tree
     * @param message the message of the commit
     */
    public static void commitAll(Path root, String message) {
        git(root, List.of("add", "--all"));
        git(root, List.of("commit", "--quiet", "--allow-empty", "-m", message));
    }

    @SneakyThrows
    private static Path committed(Path root) {
        Files.createDirectories(root);
        IsolatedAccount.repositoryAt(root);
        Files.writeString(root.resolve(DOCUMENT), "= Title\n");
        commitAll(root, "Add the document");
        return root;
    }

    private static void git(Path directory, List<String> arguments) {
        IsolatedAccount.configured().git().required(directory, FAILURE, arguments);
    }
}
