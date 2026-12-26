package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureProseMessage;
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

/**
 * A citation is written after the mark that ends the sentence it supports, so the mark is read in
 * the wording of the paragraph rather than at the end of the line. An opening paragraph that ends a
 * sentence and then cites its source introduces the numbered paragraphs below it exactly as the same
 * paragraph without the citation does, while a paragraph that ends no sentence is still reported.
 */
@ParameterizedClass
@EnumSource(Language.class)
class CitedIntroductionTest {

    private static final String CITATION
        = "footnote:named[<<the-source>>, section 2: \"+the quoted wording+\".]";

    private final Language language;

    private final String objection;

    CitedIntroductionTest(Language language) {
        this.language = language;
        this.objection = WordingCatalog.carried().formatted(StructureProseMessage.PLAIN_PARAGRAPH, language, 3);
    }

    @Test
    void acceptsAnOpeningParagraphThatEndsASentenceAndThenCitesIt(@TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, "The specification names two modules." + CITATION));
    }

    @Test
    void acceptsThatSameOpeningParagraphWithoutTheCitation(@TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, "The specification names two modules."));
    }

    @Test
    void reportsAnOpeningParagraphThatEndsNoSentence(@TempDir Path workspace) {
        assertEquals(List.of(this.objection), raised(workspace, "The specification names two modules"));
    }

    @Test
    void reportsAnOpeningParagraphWhoseCitationStandsWhereTheMarkShould(@TempDir Path workspace) {
        assertEquals(
            List.of(this.objection), raised(workspace, "The specification names two modules%s".formatted(CITATION))
        );
    }

    @SneakyThrows
    private List<String> raised(Path workspace, String opening) {
        Path written = workspace.resolve("notes.adoc");
        Files.writeString(
            written,
            "= Notes%n%n== Modules%n%n%s%n%n. The list module handles lists.%n. The person module handles people.%n"
                .formatted(opening)
        );
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document
            = new DocumentParse(repository, repository.required(written), this.language).parsed();
        return new NumberedParagraphs().findings(document).stream().map(Finding::message).toList();
    }
}
