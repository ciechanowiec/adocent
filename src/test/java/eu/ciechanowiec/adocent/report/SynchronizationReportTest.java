package eu.ciechanowiec.adocent.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/*
 * What a person reads after an initialization: the files the run changed, and a summary counting
 * every kind of change against the version the files now match.
 */
class SynchronizationReportTest {

    private static final Elapsed TOOK = new Elapsed(Duration.ofMillis(300));

    private static final Decoration PLAIN = new Decoration(false);

    private static final String VERSION = "1.4.0";

    @Test
    void namesTheFilesTheRunChangedAndCountsTheRest() {
        List<ChangedFile> changed = List.of(
            new ChangedFile("README-guideline-writing.adoc", SynchronizationReport.UPDATED),
            new ChangedFile(".adocent/adocent.yaml", SynchronizationReport.CREATED)
        );
        assertEquals(
            List.of(
                "  README-guideline-writing.adoc  updated",
                "  .adocent/adocent.yaml          created",
                "",
                "Synchronized the project files with adocent 1.4.0: 1 created, 1 updated, 5 unchanged",
                "  Init took 0.3s"
            ),
            new SynchronizationReport(changed, 5, ProjectSetup.none(), VERSION, TOOK).text(PLAIN).lines().toList()
        );
    }

    @Test
    void saysThatTheFilesAlreadyMatchWhenNothingChanged() {
        assertEquals(
            List.of("The project files already match adocent 1.4.0: 7 unchanged", "  Init took 0.3s"),
            new SynchronizationReport(List.of(), 7, ProjectSetup.none(), VERSION, TOOK).text(PLAIN).lines().toList()
        );
    }

    @Test
    void namesTheRepositoryAndTheCommitOfANewProjectAndDrawsItsFiles() {
        List<ChangedFile> changed = List.of(new ChangedFile("README.adoc", SynchronizationReport.CREATED));
        ProjectSetup setup = new ProjectSetup(
            true, Optional.of("1a2b3c4 chore: initialize the adocent documentation project"),
            List.of(".", "└── README.adoc")
        );
        assertEquals(
            List.of(
                "  README.adoc  created",
                "",
                "  Created a Git repository",
                "  Committed 1a2b3c4 chore: initialize the adocent documentation project",
                "",
                "  .",
                "  └── README.adoc",
                "",
                "Synchronized the project files with adocent 1.4.0: 1 created",
                "  Init took 0.3s"
            ),
            new SynchronizationReport(changed, 0, setup, VERSION, TOOK).text(PLAIN).lines().toList()
        );
    }
}
