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
 * Canonical Roman numbering is contextual and does not widen the acronym candidate policy.
 */
@ParameterizedClass
@EnumSource(Language.class)
class RomanNumeralAcronymTest {

    private final Language language;

    @TempDir
    private Path root;

    RomanNumeralAcronymTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {"I", "II", "III", "IV", "XIV", "XL", "MCC", "MMMCMXCIX"})
    void acceptsCanonicalNumeralsAfterANumberingLabel(String numeral) {
        assertEquals(List.of(), this.findings(this.phase() + " " + numeral + "."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"IIII", "IIV", "ICM", "XXL", "MMMM", "XYZ", "DWH", "IIIs", "MCC/CD"})
    void retainsInvalidNumeralsAndTechnicalTokensAfterALabel(String token) {
        assertEquals(1, this.findings(this.phase() + " " + token + ".").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MCC", "CDI", "DVI", "XXL", "XYZ", "DWH"})
    void requiresAnExpansionOutsideNumbering(String token) {
        assertEquals(1, this.findings(token + ".").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"III", "XIV", "XVI", "XXI", "XXX", "VIII", "XXXIX"})
    void acceptsNumeralsOfIvAndXOutsideNumbering(String numeral) {
        assertEquals(List.of(), this.findings(numeral + "."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"IIII", "IIV", "XXXX", "IXI", "IIIs"})
    void retainsInvalidNumeralsOfIvAndXOutsideNumbering(String token) {
        assertEquals(1, this.findings(token + ".").size());
    }

    @Test
    void preservesTheExistingTwoLetterBoundary() {
        assertEquals(List.of(), this.findings("CD, DC, CI, MD. CI/CD."));
    }

    @Test
    void acceptsAWrappedNumeralListWithinOneParagraph() {
        String conjunction = this.language == Language.POLISH ? "i" : "and";
        assertEquals(List.of(), this.findings("I, II,\nIII " + conjunction + " IV."));
    }

    @Test
    void retainsACollisionInAMixedList() {
        assertEquals(2, this.findings("XYZ, MCC, CD.").size());
    }

    @Test
    void acceptsAWrappedLabelWithinOneParagraph() {
        assertEquals(List.of(), this.findings(this.phase() + "\nIII."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n\n", "\n\n* ", "\n\n== "})
    void doesNotBorrowALabelFromAnotherProseOwner(String separator) {
        assertEquals(1, this.findings(this.phase() + separator + "MCC").size());
    }

    @Test
    void doesNotBorrowALabelFromAnotherTableCell() {
        assertEquals(1, this.findings("[cols=\"1,1\"]\n|===\n|" + this.phase() + " |MCC\n|===").size());
    }

    @Test
    void recognizesNumberedHeadings() {
        assertEquals(List.of(), this.findings("== " + this.phase() + " XIV"));
    }

    @Test
    @SneakyThrows
    void keepsTheSourceColumnOfAnAcronymAfterANumeral() {
        String body = this.phase() + " III: XYZ.";
        Files.writeString(this.root.resolve("part.adoc"), body + "\n");
        List<Finding> findings = this.findings("include::part.adoc[]");
        assertEquals(1, findings.size());
        assertEquals(Path.of("part.adoc"), findings.getFirst().span().path());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(body.indexOf("XYZ") + 1, findings.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"== %s III. Scope", "%s VII.", "%s XIV and %s VIII."})
    void acceptsNumeralsAfterASectionLabel(String template) {
        assertEquals(List.of(), this.findings(template.replace("%s", this.section())));
    }

    @Test
    void acceptsANumeralAfterAnInflectedPolishSectionLabel() {
        assertEquals(List.of(), this.findings(this.language == Language.POLISH ? "W sekcji III." : "In section III."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"== %s XYZ. Scope", "%s IIII.", "%s-MCC."})
    void retainsNonNumeralsAndJoinedTokensAfterASectionLabel(String template) {
        assertEquals(1, this.findings(template.replace("%s", this.section())).size());
    }

    private String section() {
        return this.language == Language.POLISH ? "Sekcja" : "Section";
    }

    private String phase() {
        return this.language == Language.POLISH ? "Faza" : "Phase";
    }

    @SneakyThrows
    private List<Finding> findings(String body) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new Acronyms(new Vocabulary(Set.of())).findings(
            new DocumentParse(repository, repository.required(input), this.language).parsed()
        );
    }
}
