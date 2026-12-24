package eu.ciechanowiec.adocent.host.initialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The initial commit is the first entry of the history every later commit-message check walks back
 * to, so its message is held to the commit rules of the software project guideline.
 */
class InitialCommitTest {

    private static final Pattern HEADER = Pattern.compile(
        "^(build|chore|ci|docs|feat|fix|perf|refactor|test)(\\([a-z0-9-]+\\))?: (?<subject>.+)$"
    );

    private static final int SHORTEST_SUBJECT = 15;

    private static final int LONGEST_LINE = 72;

    private static final List<String> BANNED = List.of("wip", "tmp", "temp", "misc", "stuff", "asdf", "fixup");

    @Test
    void writesAConventionalHeaderWithASubjectOfAllowedLength() {
        Matcher header = HEADER.matcher(InitialCommit.SUBJECT);
        assertTrue(header.matches(), InitialCommit.SUBJECT);
        String subject = header.group("subject");
        assertTrue(subject.length() >= SHORTEST_SUBJECT && subject.length() <= LONGEST_LINE, subject);
        assertFalse(subject.endsWith("."), subject);
        List<String> words = List.of(subject.toLowerCase(Locale.ROOT).split("\\W+"));
        assertTrue(BANNED.stream().noneMatch(words::contains), subject);
    }

    @Test
    void statesWhyInABodyOfShortLines() {
        assertTrue(InitialCommit.BODY.lines().allMatch(line -> line.length() <= LONGEST_LINE), InitialCommit.BODY);
        assertFalse(InitialCommit.BODY.toLowerCase(Locale.ROOT).contains("co-authored-by"));
    }

    @Test
    void refusesAnIdentityGitWouldOnlyGuess(@TempDir Path workspace) {
        InitialCommit commit = new InitialCommit(
            new ProjectRepository(workspace), IsolatedAccount.anonymous().git()
        );
        assertThrows(FailedRunException.class, () -> commit.identityVerified(workspace));
    }

    /*
     * A later run commits nothing, because the repository is there by then, so the refusal says that
     * the files wait for the person to commit them.
     */
    @Test
    @SneakyThrows
    void leavesTheFilesStagedWhenGitRefusesTheCommit(@TempDir Path workspace) {
        IsolatedAccount.repositoryAt(workspace);
        Files.writeString(workspace.resolve("notes.txt"), "notes\n");
        Path hook = Files.writeString(
            Files.createDirectories(workspace.resolve(".git/hooks")).resolve("pre-commit"), "#!/bin/sh\nexit 1\n"
        );
        Files.setPosixFilePermissions(hook, PosixFilePermissions.fromString("rwx------"));
        GitProgram git = IsolatedAccount.configured().git();
        InitialCommit commit = new InitialCommit(new ProjectRepository(workspace), git);
        FailedRunException failure = assertThrows(FailedRunException.class, commit::made);
        assertTrue(String.valueOf(failure.getMessage()).contains("commit them once Git can"));
        assertEquals("A  notes.txt", git.answer(workspace, List.of("status", "--porcelain")).output().strip());
    }
}
