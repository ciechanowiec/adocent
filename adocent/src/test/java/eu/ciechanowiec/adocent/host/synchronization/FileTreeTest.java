package eu.ciechanowiec.adocent.host.synchronization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileTreeTest {

    @Test
    @SneakyThrows
    void drawsDirectoriesFirstAndOpensNeitherGitBookkeepingNorIgnoredDirectories(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(workspace.resolve(".gitignore"), "node_modules/\n");
        Files.createDirectories(workspace.resolve("node_modules/package"));
        Files.writeString(workspace.resolve("node_modules/package/index.js"), "");
        Files.createDirectories(workspace.resolve("docs"));
        Files.writeString(workspace.resolve("docs/guide.adoc"), "");
        Files.writeString(workspace.resolve("b.txt"), "");
        List<String> lines = new FileTree(new ProjectRepository(workspace), IsolatedAccount.configured().git())
            .entries()
            .stream()
            .map(entry -> entry.branches() + entry.name() + (entry.directory() ? "/" : ""))
            .toList();
        assertEquals("├── .git/", lines.getFirst());
        assertTrue(lines.contains("│   ├── objects/"), String.join("\n", lines));
        assertTrue(lines.stream().noneMatch(line -> line.startsWith("│   │")), String.join("\n", lines));
        assertTrue(lines.contains("├── docs/"));
        assertTrue(lines.contains("│   └── guide.adoc"));
        assertTrue(lines.contains("├── node_modules/"));
        assertFalse(lines.stream().anyMatch(line -> line.contains("package")));
        assertEquals("└── b.txt", lines.getLast());
        assertTrue(lines.indexOf("├── docs/") < lines.indexOf("├── .gitignore"));
    }

    @Test
    @SneakyThrows
    void namesEachEntryByItsPathFromTheRootAndSaysWhetherItIsADirectory(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.createDirectories(workspace.resolve("docs/drafts"));
        Files.writeString(workspace.resolve("docs/drafts/plan.adoc"), "");
        List<TreeEntry> entries = new FileTree(new ProjectRepository(workspace), IsolatedAccount.configured().git())
            .entries();
        TreeEntry drafts = entries.stream().filter(entry -> "drafts".equals(entry.name())).findFirst().orElseThrow();
        TreeEntry plan = entries.stream().filter(entry -> "plan.adoc".equals(entry.name())).findFirst().orElseThrow();
        assertEquals("docs/drafts", drafts.path());
        assertTrue(drafts.directory());
        assertEquals("docs/drafts/plan.adoc", plan.path());
        assertFalse(plan.directory());
    }
}
