package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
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

    private static final String PERFECT = "'we have' writes out in full what a reader speaks as 'we've'";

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

    @ParameterizedTest
    @ValueSource(
        strings = {
            "User agents _do not_ strip the prefix.",
            "User agents __do not__ strip the prefix.",
            "User agents *do not* strip the prefix.",
            "User agents **do not** strip the prefix.",
            "The cache _does not expire_ today.",
            "The value _is not_ cached.",
            "The value *is not* cached, and it _cannot_ be cached.",
            "Do not enter damaged buildings.",
            "Do not open the valve if the gauge is not green.",
            "* Do not use the wipes on skin.",
            "Never run the job while it is paused.",
            "Never assume that the cache is not stale.",
            "_Do not_ unplug the drive.",
            "The controller shall not process data that does not match the purpose.",
            "The operator must ensure that the cache is not stale.",
            "Processing shall be lawful, and the data are not kept longer than needed.",
            "Each controller must\nconfirm that it is not in a position to identify the person.",
            "in a manner that is incompatible with those purposes",
            "The field that is captured holds the generation.",
            "A cookie that is as close as possible to the origin.",
            "The system\nthat is easier to use wins."
        }
    )
    void leavesAWrittenOutFormMeantInFull(String text) {
        assertEquals(List.of(), this.findings(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "= How is the cache refreshed?",
            "== What is a Pod?",
            "=== Tissue Changes that Are Not Cancer",
            "== Processing which does not require identification"
        }
    )
    void leavesHeadingsWrittenOut(String heading) {
        assertEquals(List.of(), this.headingFindings(heading), heading);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '"',
        value = {
            "_The cache does not expire._|'does not' writes out in full what a reader speaks as 'doesn't'",
            "_The cache does not expire today_|'does not' writes out in full what a reader speaks as 'doesn't'",
            "The cache _does not expire at noon_.|'does not' writes out in full what a reader speaks as 'doesn't'",
            "Scientific data [.underline]#do not include# notebooks.|'do not' writes out in full what a reader"
                + " speaks as 'don't'",
            "If you are inside, stay and do not run outside.|'do not' writes out in full what a reader speaks as"
                + " 'don't'",
            "Does not limit the types of applications.|'Does not' writes out in full what a reader speaks as"
                + " 'doesn't'",
            "Do not touch it. The cache is not ready.|'is not' writes out in full what a reader speaks as 'isn't'",
            "The mustard is not ready.|'is not' writes out in full what a reader speaks as 'isn't'",
            "See https://example.com/must[the page]. The cache is not ready.|'is not' writes out in full what a"
                + " reader speaks as 'isn't'",
            "That is why the cache expires.|'That is' writes out in full what a reader speaks as 'that's'",
            "The answer is no, that is all.|'that is' writes out in full what a reader speaks as 'that's'",
            "He said that is fine.|'that is' writes out in full what a reader speaks as 'that's'",
            "The cache, which is not shared, expires.|'is not' writes out in full what a reader speaks as 'isn't'"
        }
    )
    void stillReportsOrdinaryWrittenOutForms(String text, String message) {
        assertEquals(List.of(message), this.findings(text).stream().map(Finding::message).toList(), text);
    }

    @Test
    void readsTheNegationAfterARelativeThatIs() {
        String text = "Consent covers the data that is not needed.";
        List<Finding> findings = this.findings(text);
        assertEquals(List.of(NEGATIVE), findings.stream().map(Finding::message).toList());
        assertEquals(text.indexOf("is not") + 1, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Do not stop when it's.|1",
            "== When it's, the reader waits|1",
            "The controller shall ask what's.|1"
        }
    )
    void stillReportsAPositiveContractionBeforePunctuation(String text, int count) {
        assertEquals(count, this.findings(text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "We have warned the operators.",
            "We have checked the logs.",
            "We have been told twice.",
            "We have already sent the report.",
            "We have not checked the logs.",
            "Since then we have never had an outage.",
            "We have _reviewed_ the plan.",
            "When the build ends, we have\nchecked every file."
        }
    )
    void stillContractsAHaveThatOpensAPerfectTense(String text) {
        assertEquals(
            List.of(PERFECT),
            this.findings(text).stream().map(finding -> finding.message().toLowerCase(Locale.ROOT)).toList(),
            text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "We have to check the status first.",
            "So we have to wait.",
            "We have an index of every file.",
            "We have a copy of the log.",
            "We have enough time.",
            "We have only one copy.",
            "We have five open tickets.",
            "We have `checked` here.",
            "We have\n\nChecked files stay.",
            "The logs are all we have."
        }
    )
    void leavesAHaveOfObligationOrPossessionWrittenOut(String text) {
        assertEquals(List.of(), this.findings(text), text);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '"',
        value = {
            "We have to check that it is ready.|'it is' writes out in full what a reader speaks as 'it's'",
            "We have a cache that does not expire.|'does not' writes out in full what a reader speaks as 'doesn't'",
            "They said we've.|'we've' contracts a positive form immediately before punctuation; write 'we have' in"
                + " full there"
        }
    )
    void keepsTheOtherContractionsBesideALexicalHave(String text, String message) {
        assertEquals(List.of(message), this.findings(text).stream().map(Finding::message).toList(), text);
    }

    @SneakyThrows
    private List<Finding> headingFindings(String heading) {
        String body = heading.startsWith("= ") ? heading + "\n\nText.\n" : "= Title\n\n" + heading + "\n\nText.\n";
        Path input = this.root.resolve("README.adoc");
        Files.writeString(input, body);
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(
            repository, repository.required(input), Language.ENGLISH
        ).parsed();
        return new Contractions().findings(parsed);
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
