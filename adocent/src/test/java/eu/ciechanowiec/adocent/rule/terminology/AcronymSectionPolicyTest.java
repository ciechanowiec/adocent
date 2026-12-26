package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass
@EnumSource(Language.class)
class AcronymSectionPolicyTest {

    private final Language language;

    @TempDir
    private Path root;

    AcronymSectionPolicyTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void alwaysRequiresTheFirstDocumentExpansion(boolean repeat) {
        List<Finding> found = this.findings("GNI rises. gross national income (GNI).", repeat);
        assertEquals(1, found.size());
        assertTrue(
            found.getFirst().message().contains(
                this.language == Language.POLISH ? "występuje przed rozwinięciem" : "before the document expands"
            )
        );
    }

    @Test
    void falseAllowsLaterUsesAcrossTopLevelSections() {
        assertEquals(List.of(), this.findings("gross national income (GNI).\n\n== Growth\n\nGNI rises.", false));
    }

    @Test
    void falseReportsTheRepeatedExpansionWithItsOriginalLine() {
        List<Finding> found = this.findings(
            "gross national income (GNI).\n\n== Growth\n\ngross national income (GNI).", false
        );
        assertEquals(1, found.size());
        assertTrue(
            found.getFirst().message().contains(
                WordingCatalog.carried().formatted(CommonMessage.AT_LINE, this.language, 3)
            )
        );
        assertEquals(7, found.getFirst().span().startLine());
    }

    @Test
    void falseRejectsRepeatedExpansionsWithinTheSameSection() {
        assertEquals(1, this.findings("gross national income (GNI). gross national income (GNI).", false).size());
    }

    @Test
    void trueRequiresTheExpansionAgainAtTheHeadingBoundary() {
        List<Finding> found = this.findings("gross national income (GNI).\n\n== GNI Growth", true);
        assertEquals(1, found.size());
        assertTrue(
            found.getFirst().message().contains(
                this.language == Language.POLISH ? "w innej sekcji" : "in another section"
            )
        );
    }

    @Test
    void trueAcceptsTheExpansionInEachSectionAndKeepsSubsectionsTogether() {
        assertEquals(
            List.of(), this.findings(
                """
                    gross national income (GNI).

                    == Growth

                    gross national income (GNI).

                    === Details

                    GNI rises.\
                    """, true
            )
        );
    }

    @Test
    @SneakyThrows
    void falseNamesTheIncludedFileOfTheOriginalExpansion() {
        Files.writeString(this.root.resolve("part.adoc"), this.nativeText("gross national income (GNI).\n"));
        List<Finding> found = this.findings("include::part.adoc[]\n\n== Growth\n\ngross national income (GNI).", false);
        assertEquals(1, found.size());
        assertTrue(
            found.getFirst().message().contains(
                WordingCatalog.carried().formatted(CommonMessage.AT_FILE_LINE, this.language, 1, "part.adoc")
            )
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"`%s`", "[quote]\n____\n%s\n____", "[source,text]\n----\n%s\n----"})
    void neitherPolicyBorrowsAnExpansionFromProtectedMaterial(String wrapper) {
        String body = wrapper.formatted("gross national income (GNI).") + "\n\nGNI rises.";
        assertEquals(1, this.findings(body, false).size());
        assertEquals(1, this.findings(body, true).size());
    }

    @SneakyThrows
    private List<Finding> findings(String body, boolean repeat) {
        Path file = this.root.resolve("notes.adoc");
        Files.writeString(file, "= Notes\n\n" + this.nativeText(body) + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new Acronyms(new Vocabulary(Set.of()), repeat).findings(
            new DocumentParse(repository, repository.required(file), this.language).parsed()
        );
    }

    private String nativeText(String text) {
        return this.language == Language.ENGLISH ? text : text.replace(
            "gross national income", "dochód narodowy brutto"
        ).replace("GNI", "DNB").replace("rises", "rośnie").replace("Growth", "Wzrost").replace(
            "Details", "Szczegóły"
        );
    }
}
