package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BuriedVerbTest {

    @Test
    @SneakyThrows
    void placesTheNounAcrossAnIncludeWithoutOfferingAnInvalidNounEdit(@TempDir Path root) {
        Path file = root.resolve("document.adoc");
        Files.writeString(file, "= Title\n\nThe analyst performs an\ninclude::action.adoc[]\n");
        Files.writeString(root.resolve("action.adoc"), "analysis of the data.\n");
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument document = new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed();
        List<Finding> findings = new BuriedVerb().findings(document);
        assertEquals(1, findings.size());
        Finding finding = findings.getFirst();
        assertEquals("action.adoc", finding.span().path().toString());
        assertEquals(1, finding.span().startLine());
        assertEquals(1, finding.span().startColumn());
        assertEquals("analysis".length(), finding.span().endColumn());
        assertEquals(
            "'performs an analysis of' expresses an action; use 'analyze' directly "
                + "while keeping the rest of the sentence",
            finding.message()
        );
        assertTrue(finding.replacement().isEmpty());
    }
}
