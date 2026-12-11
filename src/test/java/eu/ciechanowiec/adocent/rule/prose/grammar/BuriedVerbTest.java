package eu.ciechanowiec.adocent.rule.prose.grammar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

@ParameterizedClass
@EnumSource(Language.class)
class BuriedVerbTest {

    private final Language language;

    BuriedVerbTest(Language language) {
        this.language = language;
    }

    @Test
    @SneakyThrows
    void placesTheNounAcrossAnIncludeWithoutOfferingAnInvalidNounEdit(@TempDir Path root) {
        Path file = root.resolve("document.adoc");
        String prefix = this.nativeText("The analyst performs an", "Analityk dokonał");
        String noun = this.nativeText("analysis", "analizy");
        String suffix = this.nativeText(" of the data.", " danych.");
        Files.writeString(file, "= Title\n\n" + prefix + "\ninclude::action.adoc[]\n");
        Files.writeString(root.resolve("action.adoc"), noun + suffix + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), this.language).parsed();
        List<Finding> findings = new BuriedVerb().findings(document);
        assertEquals(1, findings.size());
        Finding finding = findings.getFirst();
        assertEquals("action.adoc", finding.span().path().toString());
        assertEquals(1, finding.span().startLine());
        assertEquals(1, finding.span().startColumn());
        assertEquals(noun.length(), finding.span().endColumn());
        assertEquals(
            WordingCatalog.carried().formatted(
                ProseSentenceMessage.BURIED_VERB, this.language,
                this.nativeText("performs an analysis of", "dokonał analizy"), this.nativeText(
                    "analyze", "przeanalizować"
                )
            ),
            finding.message()
        );
        assertTrue(finding.replacement().isEmpty());
    }

    private String nativeText(String english, String polish) {
        return this.language == Language.POLISH ? polish : english;
    }
}
