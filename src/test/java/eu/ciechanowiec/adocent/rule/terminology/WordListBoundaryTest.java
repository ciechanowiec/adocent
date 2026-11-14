package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WordListBoundaryTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @EnumSource(Language.class)
    void acceptsCanonicalVersionedSpellingAndRetainsIncorrectVariants(Language language) {
        assertEquals(List.of(), this.findings("OAuth 2.0", language));
        List<Finding> findings = this.findings("OAuth 2, OAuth2, OAuth2.0, Oauth, Oauth 2.0", language);
        assertEquals(5, findings.size());
        String expected = language == Language.POLISH ? "napisz 'OAuth 2.0'" : "which is 'OAuth 2.0'";
        assertTrue(findings.stream().allMatch(finding -> finding.message().endsWith(expected)));
    }

    @SneakyThrows
    private List<Finding> findings(String text, Language language) {
        Path input = this.root.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + text + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new WordList(new Vocabulary(Set.of()))
            .findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }
}
