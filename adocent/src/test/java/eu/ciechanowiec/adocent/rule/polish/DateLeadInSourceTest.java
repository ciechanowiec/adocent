package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DateLeadInSourceTest {

    private static final int LATER_PROSE_LINE = 11;

    private static final String PHRASE = "z dnia 3 czerwca 2020 r.";

    private static final String CORRECTED = "z 3 czerwca 2020 r.";

    @ParameterizedTest
    @ValueSource(strings = {"Tytuł", "Title", "Autorzy", "Redaktor", "Tom", "Nie zarchiwizowano", "Opis"})
    void checksAllAuthoredFieldsIncludingTitles(String field, @TempDir Path root) {
        List<Finding> found = findings(root, sourceRecord(field + ":: " + PHRASE));
        assertEquals(1, found.size(), found.toString());
        assertEquals(field.length() + ":: ".length() + 1, found.getFirst().span().startColumn());
        assertEquals(Optional.of(CORRECTED), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Tytuł:: \"%s\"", "Tytuł:: `%s`", "Tytuł:: \"Ustawa\n%s\"",
            "Tytuł:: `Data:\n%s`", "[quote]\n____\nTytuł:: %s\n____"}
    )
    void protectsQuotedAndTechnicalValues(String template, @TempDir Path root) {
        assertEquals(List.of(), findings(root, sourceRecord(template.formatted(PHRASE))), template);
    }

    @Test
    void checksExactSourceTitleMentionsAndDefinedTerms(@TempDir Path root) {
        String body = "Czytaj _Ustawa " + PHRASE + "_.\n\n"
            + "Ustawa " + PHRASE + " (Ustawa) obowiązuje.\n\n" + sourceRecord("Tytuł:: Ustawa " + PHRASE);
        assertEquals(3, findings(root, body).size());
    }

    @Test
    void doesNotJoinFieldsToInventADate(@TempDir Path root) {
        assertEquals(List.of(), findings(root, sourceRecord("Tytuł:: z dnia\nOpis:: 3 czerwca 2020 r.")));
    }

    @Test
    void keepsOrdinaryProseIndependentOfFieldBoundaries(@TempDir Path root) {
        List<Finding> found = findings(root, sourceRecord("Tytuł:: " + PHRASE) + "\n\n" + PHRASE);
        assertEquals(2, found.size());
        assertEquals(
            List.of(9, LATER_PROSE_LINE), found.stream().map(finding -> finding.span().startLine()).sorted().toList()
        );
    }

    @Test
    void reportsUnlocatedFieldValuesAtTheirSourceRecordWithoutAnEdit(@TempDir Path root) {
        List<Finding> found = findings(root, uncertain("Tytuł:: " + PHRASE));
        assertEquals(1, found.size(), found.toString());
        assertEquals(6, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        assertEquals(Optional.empty(), found.getFirst().replacement());
        assertEquals(
            "Pole 'Tytuł': Napisz '%s' zamiast '%s'.".formatted(CORRECTED, PHRASE), found.getFirst().message()
        );
    }

    @Test
    void identifiesDistinctUnlocatedFieldsContainingTheSameDatePhrase(@TempDir Path root) {
        List<Finding> found = findings(root, uncertain("Tytuł:: " + PHRASE + "\nRedaktor:: " + PHRASE));
        assertEquals(2, found.size(), found.toString());
        String correction = "Napisz '%s' zamiast '%s'.".formatted(CORRECTED, PHRASE);
        assertEquals(
            List.of("Pole 'Redaktor': " + correction, "Pole 'Tytuł': " + correction),
            found.stream().map(Finding::message).sorted().toList()
        );
        assertEquals(List.of(Optional.empty(), Optional.empty()), found.stream().map(Finding::replacement).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"z dnia 3 czerwca\"", "`z dnia 3 czerwca`", "{date}"})
    void keepsUnlocatedQuotedTechnicalAndUnsubstitutedValuesProtected(String value, @TempDir Path root) {
        assertEquals(List.of(), findings(root, ":date: " + PHRASE + "\n\n" + uncertain("Tytuł:: " + value)));
    }

    @Test
    void keepsUnlocatedFieldsAndSubsequentProseIndependent(@TempDir Path root) {
        List<Finding> found = findings(root, uncertain("Tytuł:: Ustawa\n" + PHRASE) + "\n\n" + PHRASE);
        assertEquals(2, found.size(), found.toString());
        assertEquals(1, found.stream().filter(finding -> finding.replacement().isEmpty()).count());
        assertEquals(1, found.stream().filter(finding -> finding.replacement().equals(Optional.of(CORRECTED))).count());
    }

    @Test
    @SneakyThrows
    void retainsIncludedWrappedFieldsAndOrdinaryNoteCoordinates(@TempDir Path root) {
        Files.writeString(root.resolve("field.adoc"), "Tytuł:: Ustawa\nz dnia\n3 czerwca 2020 r.\n");
        Files.writeString(root.resolve("note.adoc"), "Uwaga.footnote:[z dnia\n3 czerwca 2020 r.]\n");
        List<Finding> found = findings(root, "include::note.adoc[]\n\n" + sourceRecord("include::field.adoc[]"));
        assertEquals(2, found.size(), found.toString());
        assertEquals(
            List.of(Path.of("field.adoc"), Path.of("note.adoc")), found.stream()
                .map(finding -> finding.span().path()).sorted().toList()
        );
        assertEquals(List.of(2, 1), found.stream().map(finding -> finding.span().startLine()).toList());
    }

    private static String uncertain(String field) {
        return sourceRecord(field + "\nifdef::backend-html5[]\nOpis:: opis\nendif::[]\nAutorzy:: Jan Nowak");
    }

    private static String sourceRecord(String field) {
        return "[bibliography]\n== Źródła\n\n. [[akt,Ustawa]]_Ustawa_\n+\n[horizontal.source-fields]\n" + field;
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new DateLeadIn(), body);
    }
}
