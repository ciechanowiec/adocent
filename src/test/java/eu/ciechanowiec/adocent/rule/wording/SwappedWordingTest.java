package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass
@EnumSource(Language.class)
class SwappedWordingTest {

    private static final String PREFIX = "Atlas 2";

    private static final String CANONICAL = "Atlas 2.0";

    private static final String MESSAGE = "Replace '%s' with '%s'";

    @TempDir
    private Path root;

    private final Language language;

    SwappedWordingTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"Atlas 2.0", "(Atlas 2.0).", "The _Atlas 2.0 (A2)_ protocol", "Atlas 2.0 and Atlas 2.0"})
    void acceptsACompleteCanonicalReplacementContainingTheIncorrectPattern(String text) {
        assertEquals(List.of(), this.findings(text, List.of(new WordSwap(Pattern.compile(PREFIX), CANONICAL))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Atlas 2", "Atlas 2.01", "Atlas 2.0-extra", "Atlas 2.0.1"})
    void retainsAnIncorrectFormWithoutACompleteCanonicalOccurrence(String text) {
        List<Finding> findings = this.findings(text, List.of(new WordSwap(Pattern.compile(PREFIX), CANONICAL)));
        assertEquals(1, findings.size());
        assertEquals(MESSAGE.formatted(PREFIX, CANONICAL), findings.getFirst().message());
        assertEquals(1, findings.getFirst().span().startColumn());
        assertEquals(PREFIX.length(), findings.getFirst().span().endColumn());
    }

    @Test
    void keepsTheIncorrectOccurrenceBesideACorrectOccurrence() {
        String text = CANONICAL + " and " + PREFIX;
        List<Finding> findings = this.findings(text, List.of(new WordSwap(Pattern.compile(PREFIX), CANONICAL)));
        assertEquals(1, findings.size());
        assertEquals(text.lastIndexOf(PREFIX) + 1, findings.getFirst().span().startColumn());
    }

    @Test
    void honorsTheEntryCasePolicyForCanonicalOccurrences() {
        Pattern insensitive = Pattern.compile("(?i)" + PREFIX);
        assertEquals(List.of(), this.findings("atlas 2.0", List.of(new WordSwap(insensitive, CANONICAL))));
        WordSwap exact = new WordSwap(Pattern.compile("Atlas 2|atlas 2"), CANONICAL);
        assertEquals(1, this.findings("atlas 2.0", List.of(exact)).size());
    }

    @Test
    void recognizesEachExplicitAlternativeWithoutChangingTheSuggestion() {
        String alternatives = "beta.release or beta/stable";
        WordSwap swap = new WordSwap(Pattern.compile("beta"), alternatives);
        assertEquals(List.of(), this.findings("beta.release and beta/stable", List.of(swap)));
        List<Finding> findings = this.findings("beta", List.of(swap));
        assertEquals(
            List.of(MESSAGE.formatted("beta", alternatives)), findings.stream().map(Finding::message).toList()
        );
    }

    @Test
    void namesEachAlternativeWhereTheRuleSaysSoForChoices() {
        WordSwap swap = new WordSwap(Pattern.compile("beta"), "alpha or gamma or delta");
        WordSwap pair = new WordSwap(Pattern.compile("zeta"), "eta or theta");
        WordSwap single = new WordSwap(Pattern.compile("kappa"), "lambda");
        List<WordSwap> swaps = List.of(swap, pair, single);
        Pattern combined = WordingCorpus.anyOf(
            swaps.stream().map(entry -> entry.wording().pattern()).toList(), WordingCase.EXACT
        );
        SwappedWording wording = new SwappedWording(combined, swaps);
        String choices = "write %2$s instead of '%1$s'";
        assertEquals(
            List.of(
                "write 'alpha', 'gamma' or 'delta' instead of 'beta'", "write 'eta' or 'theta' instead of 'zeta'",
                MESSAGE.formatted("kappa", "lambda")
            ),
            wording.found(this.parsed("The beta, the zeta and the kappa."), MESSAGE, choices).stream()
                .map(Finding::message).toList()
        );
        assertEquals(List.of(), wording.found(this.parsed("The alpha, the theta and the lambda."), MESSAGE, choices));
    }

    @Test
    void borrowsNoCanonicalProtectionFromAnotherEntry() {
        List<WordSwap> swaps = List.of(
            new WordSwap(Pattern.compile("old suite"), "Atlas suite"),
            new WordSwap(Pattern.compile("Atlas"), "Orion")
        );
        assertEquals(1, this.findings("Atlas suite", swaps).size());
    }

    @Test
    void reportsAnEntryThatLooksPastTheWordingItReportsOnlyWhereTheContextFollows() {
        List<WordSwap> swaps = List.of(new WordSwap(Pattern.compile("halt(?= the (?:pump|valve))"), "stop"));
        List<Finding> findings = this.findings("Halt the line, then halt the pump.", swaps);
        assertEquals(List.of(MESSAGE.formatted("halt", "stop")), findings.stream().map(Finding::message).toList());
        assertEquals("Halt the line, then ".length() + 1, findings.getFirst().span().startColumn());
        assertEquals("Halt the line, then halt".length(), findings.getFirst().span().endColumn());
        assertEquals(List.of(), this.findings("Halt the line and halt the flow.", swaps));
        assertEquals(List.of(), this.findings("The halt is short.", swaps));
    }

    @Test
    void failsWhenAMatchedExpressionHasNoOwningEntry() {
        SwappedWording wording = new SwappedWording(Pattern.compile("absent"), List.of());
        ParsedDocument parsed = this.parsed("The absent entry.");
        assertThrows(FailedRunException.class, () -> wording.found(parsed, MESSAGE));
    }

    private List<Finding> findings(String text, List<WordSwap> swaps) {
        Pattern combined = WordingCorpus.anyOf(
            swaps.stream().map(swap -> swap.wording().pattern()).toList(), WordingCase.EXACT
        );
        return new SwappedWording(combined, swaps).found(this.parsed(text), MESSAGE);
    }

    @SneakyThrows
    private ParsedDocument parsed(String text) {
        Path input = this.root.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + text + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
