package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

/**
 * An amount or a quantity is written in the one number notation of the document's language, and
 * each variant is reported with the established form.
 */
class NumberFormatTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvFileSource(resources = "/convention/number-format/failing.csv", numLinesToSkip = 1)
    void reportsAVariantNotationWithTheEstablishedForm(
        Language language, String sentence, String found, String repair
    ) {
        List<Finding> findings = this.findings(language, sentence, Set.of());
        assertEquals(1, findings.size(), sentence);
        Finding finding = findings.getFirst();
        assertEquals(sentence.indexOf(found) + 1, finding.span().startColumn(), sentence);
        assertEquals(sentence.indexOf(found) + found.length(), finding.span().endColumn(), sentence);
        assertEquals(Optional.of(repair), finding.replacement(), sentence);
        String write = language == Language.POLISH ? "Napisz '" : "Write '";
        assertTrue(finding.message().startsWith(write + repair + "': "), finding.message());
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/convention/number-format/passing.csv", numLinesToSkip = 1)
    void acceptsTheEstablishedFormAndNumbersThatAreNoAmounts(Language language, String sentence) {
        assertEquals(List.of(), this.findings(language, sentence, Set.of()), sentence);
    }

    @Test
    void preservesAnExactDeclaredNameButKeepsTheSameAmountOutsideIt() {
        String name = "Fundusz 7 000 zł";
        List<Finding> found = this.findings(
            Language.POLISH, "Fundusz 7 000 zł wypłaca stypendia.\n\nStypendium wynosi 7 000 zł.", Set.of(name)
        );
        assertEquals(1, found.size());
        assertEquals(5, found.getFirst().span().startLine());
    }

    @Test
    void readsAWholeParagraphMarkedAsTheOtherLanguageWithNoPolishNotation() {
        assertEquals(
            List.of(), this.findings(Language.POLISH, "[.lang-en]\nThe grant totals $5,000 and 12,000 USD.", Set.of())
        );
    }

    @Test
    void keepsTheNotationOfAQuoteBlock() {
        assertEquals(
            List.of(), this.findings(Language.ENGLISH, "[quote]\n____\nThe grant totals $5000.\n____", Set.of())
        );
    }

    @SneakyThrows
    private List<Finding> findings(Language language, String body, Set<String> names) {
        Path file = this.root.resolve("amounts.adoc");
        Files.writeString(file, "= Amounts\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), language).parsed();
        return new NumberFormat(new Vocabulary(names)).findings(document);
    }
}
