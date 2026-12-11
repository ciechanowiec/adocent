package eu.ciechanowiec.adocent.rule.prose.fluff;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.precision.Jargon;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The English management and marketing phrases of the jargon and cliche lists.
 *
 * <p>Such a phrase hides an empty sentence behind ordinary nouns, which keeps the sentence below
 * the concreteness cap. The accepted sentences carry the legitimate uses the lists leave alone, such
 * as value added tax and proactive monitoring.
 */
class ManagementPhrasesTest {

    @TempDir
    private Path root;

    static Stream<Arguments> rejected() {
        return Stream.of(
            Arguments.of(new Jargon(), "Customer satisfaction and operational excellence remain our focus."),
            Arguments.of(new Jargon(), "The team creates added value for every client."),
            Arguments.of(new Jargon(), "We support talent through a culture of openness."),
            Arguments.of(new Jargon(), "The project strengthens institutional capacity in the region."),
            Arguments.of(new Cliches(), "We deliver comprehensive solutions for business."),
            Arguments.of(new Cliches(), "Innovation is the foundation of our success."),
            Arguments.of(new Cliches(), "We build competitive advantage through quality."),
            Arguments.of(new Cliches(), "Our startup changes the world for the better."),
            Arguments.of(new Cliches(), "The team keeps thinking outside the box."),
            Arguments.of(new Jargon(), "The new feature is a win-win for the team.")
        );
    }

    static Stream<Arguments> accepted() {
        return Stream.of(
            Arguments.of(new Jargon(), "The invoice shows the value added tax."),
            Arguments.of(new Jargon(), "The team set up proactive monitoring of the disks."),
            Arguments.of(new Cliches(), "The engineer found a solution to the leak."),
            Arguments.of(new Cliches(), "The report compares the capacity of two pumps."),
            Arguments.of(new Cliches(), "The tenant may not change the way the premises are used."),
            Arguments.of(new Jargon(), "The operating system takes part of the operational memory."),
            Arguments.of(new Jargon(), "The bid ended in a narrow win for the team.")
        );
    }

    @ParameterizedTest
    @MethodSource("rejected")
    void objectsToAManagementPhrase(BuiltInCheck check, String text) {
        assertEquals(1, checked(check, text).size(), text);
    }

    @ParameterizedTest
    @MethodSource("accepted")
    void leavesOrdinaryEnglishAlone(BuiltInCheck check, String text) {
        assertEquals(List.of(), checked(check, text), text);
    }

    @SneakyThrows
    private List<Finding> checked(BuiltInCheck check, String text) {
        Path file = this.root.resolve("document.adoc");
        Files.writeString(file, "= Document\n\n" + text + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return check.findings(new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed());
    }
}
