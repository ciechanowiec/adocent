package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The object pronouns stay separate from predicates without hiding genuine contraction findings.
 */
class ContractionsTest {

    private static final String NEGATIVE = "'is not' writes out in full what a reader speaks as 'isn't'";

    private static final String POSITIVE = "'it is' writes out in full what a reader speaks as 'it's'";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Every file under it is a foreign file.",
            "The message reaches the boundary and only a fault before it is reported.",
            "The check ends while another named tag opened inside it is still open.",
            "The character before it is a space.",
            "A locator giving it is reported when the numbers differ.",
            "A worker carrying it is waiting.",
            "The package behind it is fragile.",
            "That device below it is newer.",
            "The named input near it is optional.",
            "The sample covered by it is dry.",
            "_Every file under it is ready._",
            "__A worker carrying it is waiting.__",
            "It stays, as in _Every file under it is ready._ and _A worker carrying it is waiting._"
        }
    )
    void leavesObjectPronounsInsideSupportedSubjectsExpanded(String text) {
        assertEquals(List.of(), this.findings(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "It is ready.",
            "It stops before it is ready.",
            "The server stops before it is ready.",
            "The server will stop before it is ready.",
            "The operator read text before it is archived.",
            "The operator confirms that it is ready.",
            "Because it is late, we should leave.",
            "Considering it is late, we should leave.",
            "The file `stops` before it is copied.",
            "_It stops before it is ready._",
            "It stays, as in _It stops before it is ready._",
            "The file_name under it is ready."
        }
    )
    void stillRequiresGenuineSubjectContractions(String text) {
        assertEquals(
            List.of(POSITIVE),
            this.findings(text).stream().map(finding -> finding.message().toLowerCase(Locale.ROOT)).toList(),
            text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The file under it is not ready.",
            "The file under it is not.",
            "A worker carrying it is not ready.",
            "_The file under it is not ready._"
        }
    )
    void retainsTheOverlappingNegativeAfterAnObjectPronoun(String text) {
        List<Finding> findings = this.findings(text);
        assertEquals(List.of(NEGATIVE), findings.stream().map(Finding::message).toList());
        assertEquals(text.indexOf("is not") + 1, findings.getFirst().span().startColumn());
    }

    @Test
    void reportsOnlyTheFirstContractionOfAnOrdinaryExpandedNegative() {
        assertEquals(
            List.of(POSITIVE),
            this.findings("It is not ready.").stream()
                .map(finding -> finding.message().toLowerCase(Locale.ROOT)).toList()
        );
    }

    @Test
    void readsAnItalicExpandedNegativeAtItsFirstContractiblePair() {
        List<Finding> findings = this.findings("_It is not ready._");
        assertEquals(
            List.of(POSITIVE),
            findings.stream().map(finding -> finding.message().toLowerCase(Locale.ROOT)).toList()
        );
        assertEquals(2, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "It is.|0",
            "When it is, the reader can see that.|0",
            "It's not ready.|0",
            "It isn't ready.|0",
            "It's.|1",
            "When it's, the reader can see that.|1",
            "Do you know what's?|1",
            "The cache is not.|1"
        }
    )
    void preservesTheExistingPunctuationPolicy(String text, int count) {
        assertEquals(count, this.findings(text).size(), text);
    }

    @Test
    void recognizesAnObjectAcrossAnOrdinarySourceWrap() {
        assertEquals(List.of(), this.findings("Every file\nunder it is ready."));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The file\n\nBefore it is ready.",
            "[cols=\"1,1\"]\n|===\n|The file |before it is ready.\n|==="
        }
    )
    void doesNotBorrowASubjectFromAnotherParagraphOrCell(String text) {
        assertEquals(List.of(POSITIVE), this.findings(text).stream().map(Finding::message).toList());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "`It is ready.`",
            "[source,text]\n----\nIt is ready.\n----",
            "[quote]\n____\nIt is ready.\n____"
        }
    )
    void retainsExistingLiteralAndQuotationProtection(String text) {
        assertEquals(List.of(), this.findings(text));
    }

    @Test
    @SneakyThrows
    void keepsTheNegativeFindingInTheIncludedFileThatWritesIt() {
        Path predicate = Path.of("predicate.adoc");
        String text = "under it is not ready.";
        Files.writeString(this.root.resolve("subject.adoc"), "Every file\n");
        Files.writeString(this.root.resolve(predicate), text + "\n");
        List<Finding> findings = this.findings("include::subject.adoc[]\ninclude::predicate.adoc[]");
        int column = text.indexOf("is not") + 1;
        assertEquals(List.of(NEGATIVE), findings.stream().map(Finding::message).toList());
        assertEquals(
            new SourceSpan(predicate, 1, column, 1, column + "is not".length() - 1),
            findings.getFirst().span()
        );
    }

    @SneakyThrows
    private List<Finding> findings(String body) {
        Path input = this.root.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(
            repository, repository.required(input), Language.ENGLISH
        ).parsed();
        return new Contractions().findings(parsed);
    }
}
