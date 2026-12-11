package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * An acronym the project vocabulary declares is familiar to the readers of that project, so it needs
 * no expansion before its first use. An acronym the vocabulary never names still needs one, and the
 * office formats the embedded corpus carries need none from any project.
 */
@ParameterizedClass
@EnumSource(Language.class)
class VocabularyAcronymTest {

    private static final String DECLARED = "ZQD";

    private static final String UNDECLARED = "WVT";

    private static final String FILE = "notes.adoc";

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private final Language language;

    VocabularyAcronymTest(Language language) {
        this.language = language;
    }

    @Test
    void acceptsAnAcronymTheProjectVocabularyDeclares(@TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, DECLARED, new Vocabulary(Set.of(DECLARED))));
    }

    @Test
    void reportsThatSameAcronymWhereTheVocabularyDeclaresNothing(@TempDir Path workspace) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(
                    TerminologyMessage.ACRONYM_UNEXPANDED, this.language, DECLARED, DECLARED
                )
            ), raised(workspace, DECLARED, NOTHING)
        );
    }

    @Test
    void reportsAnAcronymTheVocabularyLeavesUndeclared(@TempDir Path workspace) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(
                    TerminologyMessage.ACRONYM_UNEXPANDED, this.language, UNDECLARED, UNDECLARED
                )
            ),
            raised(workspace, UNDECLARED, new Vocabulary(Set.of(DECLARED)))
        );
    }

    @Test
    void acceptsTheOfficeDocumentFormatsTheCorpusNames(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            Stream.of("PPT", "PPTX", "XLS", "XLSX")
                .flatMap(acronym -> raised(workspace, acronym, NOTHING).stream())
                .toList()
        );
    }

    @Test
    void acceptsALowercaseExpansionBeforeTheNextUse(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new Acronyms(NOTHING).findings(
                document(workspace, "The report states gross national income (GNI). GNI increased.")
            )
        );
    }

    @Test
    void requiresAnExpansionForAnAcronymRemovedFromTheFamiliarCorpus(@TempDir Path workspace) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, this.language, "WAF", "WAF")
            ), raised(workspace, "WAF", NOTHING)
        );
        assertEquals(
            List.of(), new Acronyms(NOTHING).findings(
                document(workspace, "The web application firewall (WAF) checks requests. WAF logs are retained.")
            )
        );
    }

    @Test
    void stillReportsAUseBeforeALaterLowercaseExpansion(@TempDir Path workspace) {
        assertEquals(
            List.of(3),
            new Acronyms(NOTHING).findings(
                document(workspace, "GNI increased.\n\nThe report states gross national income (GNI).")
            ).stream().map(finding -> finding.span().startLine()).toList()
        );
    }

    @Test
    void reportsParenthesesThatDoNotExpandTheAcronym(@TempDir Path workspace) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, this.language, "GNI", "GNI")
            ),
            new Acronyms(NOTHING).findings(document(workspace, "The value is (GNI)."))
                .stream().map(Finding::message).toList()
        );
    }

    private List<String> raised(Path workspace, String acronym, Vocabulary vocabulary) {
        return new Acronyms(vocabulary).findings(
            document(workspace, "The calendar covers %s racing.".formatted(acronym))
        ).stream().map(Finding::message).toList();
    }

    @SneakyThrows
    private ParsedDocument document(Path workspace, String prose) {
        Path written = workspace.resolve(FILE);
        Files.writeString(written, "= Notes%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(written), this.language).parsed();
    }
}
