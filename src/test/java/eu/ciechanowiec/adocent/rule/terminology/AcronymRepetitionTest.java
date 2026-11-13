package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * After an acronym's expansion, its scope holds only the acronym: the full name written again and a
 * second expansion are reported in both policies, each inside its own scope.
 */
@ParameterizedClass
@EnumSource(Language.class)
class AcronymRepetitionTest {

    private static final String GNI = "GNI";

    private final Language language;

    @TempDir
    private Path root;

    AcronymRepetitionTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void reportsTheFullNameWrittenAgainAfterTheExpansion(boolean each) {
        List<Finding> found = this.findings(
            "gross national income (GNI) rises. Then gross national income falls.", each
        );
        assertEquals(
            List.of(
                "'%s' was already shortened to '%s' at line 3; write '%s'".formatted(
                    this.text("gross national income"), this.text(GNI), this.text(GNI)
                )
            ),
            found.stream().map(Finding::message).toList()
        );
        assertEquals(
            this.text("gross national income (GNI) rises. Then ").length() + 1, found.getFirst().span().startColumn()
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void readsTheFullNameWhateverItsLetterCase(boolean each) {
        assertEquals(
            1, this.findings("gross national income (GNI) rises.\n\nGross national income falls.", each).size()
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void acceptsTheFullNameBeforeItsExpansionAndInsideLongerWords(boolean each) {
        assertEquals(
            List.of(), this.findings("Data on gross national income exist. gross national income (GNI) rises.", each)
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void acceptsAnotherFormOfTheFullName(boolean each) {
        String body = this.language == Language.ENGLISH
            ? "gross national income (GNI) rises. Both gross national incomes fall."
            : "dochód narodowy brutto (DNB) rośnie. Wzrost dochodu narodowego brutto trwa.";
        assertEquals(List.of(), this.findings(body, each));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void leavesCapitalizedLabelsThatSpellNothingUnreported(boolean each) {
        String body = this.language == Language.ENGLISH ? "Budget (XYZ) rises. Actual (XYZ) falls. Budget ends."
            : "Budżet (XYZ) rośnie. Wykonanie (XYZ) spada. Budżet się kończy.";
        assertEquals(List.of(), this.findings(body, each));
    }

    @Test
    void eachSectionAcceptsTheFullNameInTheNextSection() {
        assertEquals(
            List.of(), this.findings(
                "gross national income (GNI) rises.\n\n== Growth\n\nThe gross national income falls.", true
            )
        );
    }

    @Test
    void onceReportsTheFullNameInTheNextSection() {
        assertEquals(
            1, this.findings(
                "gross national income (GNI) rises.\n\n== Growth\n\nThe gross national income falls.", false
            ).size()
        );
    }

    @Test
    void eachSectionReportsTheSecondExpansionInTheSameSection() {
        List<Finding> found = this.findings(
            "gross national income (GNI) rises.\n\nThe gross national income (GNI) falls.", true
        );
        assertEquals(1, found.size());
        assertEquals(5, found.getFirst().span().startLine());
        assertEquals(
            "'%s' was already expanded at line 3; use the acronym alone".formatted(this.text(GNI)),
            found.getFirst().message()
        );
    }

    @Test
    void eachSectionAcceptsOneExpansionInEachSection() {
        assertEquals(
            List.of(), this.findings(
                "gross national income (GNI) rises.\n\n== Growth\n\nThe gross national income (GNI) falls.", true
            )
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void namesTheEstablishedFormWhenAnotherSectionHoldsTheExpansion(boolean each) {
        List<Finding> found = this.findings("Before GNI rises, gross national income (GNI) falls.", each);
        assertEquals(
            "'%s' is used before the document expands it; write its full name followed by '(%s)'".formatted(
                this.text(GNI), this.text(GNI)
            ), found.getFirst().message()
        );
        if (each) {
            List<Finding> later = this.findings("gross national income (GNI) falls.\n\n== Growth\n\nGNI rises.", true);
            assertEquals(
                "'%s' is spelled out at line 3, in another section; write '%s' at its first use in this section"
                    .formatted(this.text(GNI), this.text("gross national income (GNI)")), later.getFirst().message()
            );
        }
    }

    @SneakyThrows
    private List<Finding> findings(String body, boolean each) {
        Path file = this.root.resolve("notes.adoc");
        Files.writeString(file, "= Notes\n\n" + this.text(body) + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new Acronyms(new Vocabulary(Set.of()), each).findings(
            new DocumentParse(repository, repository.required(file), this.language).parsed()
        );
    }

    private String text(String english) {
        return this.language == Language.ENGLISH ? english : english
            .replace("Data on gross national income exist", "Dane o dochodzie narodowym brutto istnieją")
            .replace("gross national income", "dochód narodowy brutto")
            .replace("Gross national income", "Dochód narodowy brutto").replace("GNI", "DNB")
            .replace("Before DNB rises,", "Zanim DNB wzrośnie,").replace("Then", "Potem")
            .replace("The dochód", "Ten dochód").replace("rises", "rośnie").replace("falls", "spada")
            .replace("Growth", "Wzrost");
    }
}
