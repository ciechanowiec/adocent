package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.synchronization.TreeEntry;
import java.io.File;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * What a person reads after setting a project up: what was set up, the files as a tree with a note
 * beside those adocent wrote, the next steps, and a summary counting the files.
 */
class SetupReportTest {

    private static final Elapsed TOOK = new Elapsed(Duration.ofMillis(300));

    private static final String VERSION = "1.4.0";

    private static final String README = "README.adoc";

    private static final Path DIRECTORY = Path.of(File.separator, "work", "offer");

    private static final String BLUE_BOLD = "\033[1m\033[34m";

    private static final List<TreeEntry> TREE = List.of(
        new TreeEntry("├── ", ".adocent", true, ".adocent"),
        new TreeEntry("│   └── ", "adocent.yaml", false, ".adocent/adocent.yaml"),
        new TreeEntry("├── ", ".git", true, ".git"),
        new TreeEntry("│   └── ", "HEAD", false, ".git/HEAD"),
        new TreeEntry("├── ", "notes.txt", false, "notes.txt"),
        new TreeEntry("└── ", README, false, README)
    );

    @Test
    void drawsTheNewProjectWithNotesAndNextSteps() {
        SetupProject project = new SetupProject(DIRECTORY, "1a2b3c4", README, true);
        assertEquals(
            List.of(
                "Created a new adocent project in offer",
                "",
                "  /work/offer/",
                "  ├── .adocent/           adocent's own files",
                "  │   └── adocent.yaml    project settings",
                "  ├── .git/               Git repository, initial commit 1a2b3c4",
                "  │   └── HEAD",
                "  ├── notes.txt",
                "  └── README.adoc         your document: start writing here",
                "",
                "  Next steps",
                "    1. Write README.adoc",
                "    2. Check it:   adocent lint README.adoc",
                "    3. Export it:  adocent convert README.adoc --to html --to pdf --to docx",
                "",
                "Set up with adocent 1.4.0: 10 files created, 1 unchanged",
                "  Init took 0.3s"
            ),
            report(project).text(new Decoration(false)).lines().toList()
        );
    }

    @Test
    void namesAReadmeItDidNotWrite() {
        SetupProject project = new SetupProject(DIRECTORY, "1a2b3c4", "../README.adoc", false);
        List<String> lines = report(project).text(new Decoration(false)).lines().toList();
        assertTrue(lines.contains("  └── README.adoc         your document"), String.join("\n", lines));
        assertTrue(lines.contains("    2. Check it:   adocent lint ../README.adoc"), String.join("\n", lines));
    }

    @Test
    void namesNoCommandToAPersonWithoutTheLauncher() {
        SetupProject project = new SetupProject(DIRECTORY, "1a2b3c4", README, true);
        String text = report(project).withCommands(false).text(new Decoration(false));
        assertTrue(text.contains("    1. Write README.adoc"), text);
        assertFalse(text.contains("adocent lint"), text);
        assertFalse(text.contains("adocent convert"), text);
    }

    @Test
    void colorsDirectoriesApartFromFiles() {
        SetupProject project = new SetupProject(DIRECTORY, "1a2b3c4", README, true);
        String text = report(project).text(new Decoration(true));
        assertTrue(text.contains(BLUE_BOLD + ".adocent/"), text);
        assertTrue(text.contains(BLUE_BOLD + "/work/offer/"), text);
        assertTrue(text.contains("\033[0mnotes.txt"), text);
        assertTrue(text.contains("\033[1m\033[32mREADME.adoc"), text);
    }

    @Test
    void namesWhatACountCountsOnlyOnceAndInTheRightNumber() {
        assertEquals("1 file created, 9 unchanged", new FileCounts(1, 0, 0, 9).written());
        assertEquals("2 files updated", new FileCounts(0, 2, 0, 0).written());
    }

    private static SetupReport report(SetupProject project) {
        return new SetupReport(project, TREE, new FileCounts(10, 0, 0, 1), VERSION, TOOK, List.of(), true);
    }
}
