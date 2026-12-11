package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.Gathered;
import eu.ciechanowiec.adocent.host.GitCommand;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.git.GitMode;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteCheck;
import eu.ciechanowiec.adocent.rule.source.quote.QuoteOutcome;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletionException;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The evidence of a document is gathered once and kept: a search is not run again when a rule asks
 * a second time, an answer from version control is the one answer, a failure adocent states reaches
 * the rule as it was thrown while any other stays wrapped, and the checks about a quote are the ones
 * handed out last.
 */
@ParameterizedClass
@EnumSource(Language.class)
class ProjectEvidenceTest {

    private static final String SENTENCE = "The retention period is 90 calendar days.";

    private static final String OTHER = "Nothing of the kind is written here.";

    private static final String UNSTATED = "The reading stopped for no stated reason";

    private static final String ARCHIVE = ".adocent/resources/sources/source.txt";

    private static final String DOCUMENT = """
        = Notes

        The period is stated.footnote:key[<<copy>>, line 1: "+retention period+".]

        [[sources]]
        == Sources

        . [[copy,Source Copy]]_Source Copy_
        [horizontal.source-fields]
        Title:: Source copy
        Type:: System output
        System:: Test fixture
        Archived as:: `.adocent/resources/sources/source.txt`
        SHA-256:: `+aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa+`
        """;

    private static final List<String> QUOTED = List.of("QuoteFound", "QuoteLocated", "QuoteOcr", "QuoteUnverifiable");

    private final Language language;

    ProjectEvidenceTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void searchesTheQuotesOfADocumentOnce(@TempDir Path workspace) {
        Path archive = workspace.resolve(ARCHIVE);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, SENTENCE);
        SourceReading reading = new SourceWorkspace(workspace, this.language).reading(DOCUMENT);
        ProjectEvidence evidence = new ProjectEvidence(reading.repository());
        List<QuoteOutcome> first = outcomes(evidence.quotes(reading.parsed()));
        Files.writeString(archive, OTHER);
        assertEquals(List.of(QuoteOutcome.VERIFIED), first);
        assertEquals(first, outcomes(evidence.quotes(reading.parsed())));
    }

    @Test
    @SneakyThrows
    void searchesAheadWhatARuleAsksForLater(@TempDir Path workspace) {
        Path archive = workspace.resolve(ARCHIVE);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, SENTENCE);
        SourceReading reading = new SourceWorkspace(workspace, this.language).reading(DOCUMENT);
        ProjectEvidence evidence = new ProjectEvidence(reading.repository());
        evidence.quotesAhead(reading.parsed());
        assertEquals(List.of(QuoteOutcome.VERIFIED), outcomes(evidence.quotes(reading.parsed())));
    }

    @Test
    void asksVersionControlAboutADocumentOnce(@TempDir Path workspace) {
        new GitCommand(workspace).said("init", "-q");
        SourceReading reading = new SourceWorkspace(workspace, this.language).reading(DOCUMENT);
        ProjectEvidence evidence = new ProjectEvidence(reading.repository());
        evidence.pinningAhead(reading.parsed());
        assertSame(evidence.pinning(reading.parsed()), evidence.pinning(reading.parsed()));
    }

    @Test
    void answersWithTheFailureTheGatheringThrew() {
        FailedRunException thrown = new FailedRunException("The reading failed");
        Gathered<String> gathered = Gathered.started(() -> failing(thrown), UNSTATED);
        assertEquals(thrown.getMessage(), assertThrows(FailedRunException.class, gathered::joined).getMessage());
    }

    @Test
    void leavesAFailureNoRunStatesWrapped() {
        IOException thrown = new IOException("The reading failed");
        Gathered<String> gathered = Gathered.started(() -> failing(thrown), UNSTATED);
        assertSame(thrown, assertThrows(CompletionException.class, gathered::joined).getCause());
    }

    @Test
    void handsOutTheChecksAboutAQuoteLast(@TempDir Path workspace) {
        SourceChecks checks = new SourceChecks(
            new SourceWorkspace(workspace, this.language).reading(DOCUMENT).repository()
        );
        assertEquals(QUOTED, checks.deferred().stream().map(check -> check.id().name()).toList());
        assertEquals(
            checks.all().stream().map(BuiltInCheck::id).toList().size(),
            checks.ahead().size() + checks.deferred().size()
        );
        assertTrue(checks.ahead().stream().map(check -> check.id().name()).noneMatch(QUOTED::contains));
    }

    @Test
    @SneakyThrows
    void gathersOnlyWhatTheChecksThatRunWouldRead(@TempDir Path workspace) {
        Path archive = workspace.resolve(ARCHIVE);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, SENTENCE);
        SourceReading reading = new SourceWorkspace(workspace, this.language).reading(DOCUMENT);
        SourceChecks checks = new SourceChecks(reading.repository());
        checks.gathered(reading.parsed(), check -> QUOTED.contains(check.id().name()));
        List<QuoteOutcome> outcomes = outcomes(checks.evidence().quotes(reading.parsed()));
        assertEquals(List.of(QuoteOutcome.VERIFIED), outcomes);
        new GitCommand(workspace).said("init", "-q");
        assertEquals(GitMode.DRAFT, checks.evidence().pinning(reading.parsed()).mode());
    }

    @Test
    @SneakyThrows
    void gathersNoQuoteAheadWhenNoCheckAboutAQuoteRuns(@TempDir Path workspace) {
        Path archive = workspace.resolve(ARCHIVE);
        Files.createDirectories(archive.getParent());
        Files.writeString(archive, SENTENCE);
        SourceReading reading = new SourceWorkspace(workspace, this.language).reading(DOCUMENT);
        SourceChecks checks = new SourceChecks(reading.repository());
        checks.gathered(reading.parsed(), _ -> false);
        Files.writeString(archive, OTHER);
        assertEquals(List.of(QuoteOutcome.MISSING), outcomes(checks.evidence().quotes(reading.parsed())));
    }

    private static List<QuoteOutcome> outcomes(List<QuoteCheck> checks) {
        return checks.stream().map(QuoteCheck::outcome).toList();
    }

    /*
     * A reading that stops with whatever it was handed, checked or not, the way a reading on the
     * pool stops.
     */
    @SneakyThrows
    private static String failing(Exception thrown) {
        throw thrown;
    }
}
