package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.rule.LanguageText;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

class CurrencyCodeTest {

    @ParameterizedTest
    @ValueSource(strings = {"5000 PLN", "5000[U+00A0]PLN", "PLN", "(PLN)", "*PLN*", "_PLN_", "PLN,", "PLN/zł"})
    void replacesStandaloneCodesWithoutRequiringAnAmount(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        List<Finding> found = findings(root, "Waluta: " + text + ".");
        assertEquals(1, found.size());
        assertEquals(Optional.of("zł"), found.getFirst().replacement());
        assertEquals("Write 'zł' instead of 'PLN' outside a table cell", found.getFirst().message());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== PLN", "* PLN", ".PLN\n[example]\n====\nOpis.\n====", "Uwaga.footnote:[PLN.]",
            "Uwaga.footnote:[Waluta:\nPLN.]", "[NOTE]\n====\nPLN\n====", "NOTE: PLN",
            "Polska Liga Naukowa (PLN) działa. PLN odpowiada.", "https://example.org[PLN]",
            "Waluta [.lang-en]#PLN#.", "Waluta [.lang-la]#PLN#.", "[.lang-la]\nPLN",
            "Uwaga.footnote:[Waluta [.lang-en]#PLN#.]"}
    )
    void checksHeadingsItemsCaptionsNotesAndDefinedTerms(String text, @TempDir Path root) {
        assertEquals(text.startsWith("Polska") ? 2 : 1, findings(root, text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"5000 zł", "USD", "EUR", "pln", "Pln", "PLNX", "XPLN", "PLN1", "1PLN", "PLN_", "_PLN",
            "PLN[U+0301]", "a[U+0301]PLN", "`currency: PLN`", "https://example.org/PLN", "link:PLN.adoc[Raport]",
            "\"PLN\"", "'PLN'", "[U+201E]PLN[U+201D]", "\"`PLN`\"", "[quote]\n____\nPLN\n____",
            "[source,yaml]\n----\ncurrency: PLN\n----", "// PLN", ":currency: PLN", "[.lang-en]\nPLN",
            "Tekst.footnote:[<<raport>>, strona 1: \"+5000 PLN+\".]"}
    )
    void preservesQuotedEvidenceTechnicalSyntaxAndTokenBoundaries(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "|===\n|PLN |5000 PLN\n|===", """
                [cols="a,a"]
                |===
                |PLN

                * PLN

                PLN
                |PLN
                |===\
                """, "[format=csv]\n|===\nWaluta,Kwota\nPLN,5000 PLN\n|===",
            "[format=dsv]\n|===\nPLN:5000 PLN\n|==="
        }
    )
    void acceptsNativeCellsIncludingNestedContentAndAlternateSeparators(String table, @TempDir Path root) {
        assertEquals(List.of(), findings(root, table), table);
    }

    @Test
    void keepsTheTableCaptionAndNeighboringProseChecked(@TempDir Path root) {
        List<Finding> found = findings(root, "PLN\n\n.PLN\n|===\n|PLN\n|===\n\nPLN");
        assertEquals(List.of(3, 5, 10), found.stream().map(finding -> finding.span().startLine()).sorted().toList());
    }

    @Test
    void checksOrdinaryNotesAttachedToCellsAsSeparateAuthoredWording(@TempDir Path root) {
        String cell = "|PLN footnote:[PLN, `PLN` i \"PLN\".]";
        List<Finding> found = findings(root, "|===\n" + cell + "\n|===");
        assertEquals(1, found.size(), found.toString());
        assertEquals(cell.indexOf("[PLN") + 2, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Tytuł", "Autorzy", "Redaktor", "Tom", "Nie zarchiwizowano", "Opis"})
    void checksEveryAuthoredFieldIncludingTheExactTitle(String field, @TempDir Path root) {
        List<Finding> found = findings(root, sourceRecord(field + ":: PLN"));
        assertEquals(1, found.size(), found.toString());
        assertEquals(field.length() + ":: ".length() + 1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"Tytuł:: \"PLN\"", "Tytuł:: `PLN`", "Tytuł:: https://example.org/PLN",
            "Tytuł:: \"Kwota\nPLN\"", "Tytuł:: \"`Kwota\nPLN`\"", "Tytuł:: `currency:\nPLN`"}
    )
    void preservesQuotedAndTechnicalFieldValuesAcrossWrappedLines(String field, @TempDir Path root) {
        assertEquals(List.of(), findings(root, sourceRecord(field)), field);
    }

    @Test
    void readsAnExactTitleMentionWithoutTreatingItAsAQuotation(@TempDir Path root) {
        List<Finding> found = findings(root, "Czytaj _Raport PLN_.\n\n" + sourceRecord("Tytuł:: Raport PLN"));
        assertEquals(2, found.size());
    }

    @Test
    void reportsAnUnlocatedNativeFieldAtItsOwnerWithoutInventingAnEdit(@TempDir Path root) {
        List<Finding> found = findings(
            root, sourceRecord("Tytuł:: PLN\nifdef::backend-html5[]\nOpis:: opis\nendif::[]\nAutorzy:: Jan Nowak")
        );
        assertEquals(1, found.size(), found.toString());
        assertEquals(6, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        assertEquals(Optional.empty(), found.getFirst().replacement());
    }

    @Test
    void keepsProseAfterAnUnlocatedWrappedFieldIndependent(@TempDir Path root) {
        List<Finding> found = findings(
            root, sourceRecord(
                """
                    Tytuł:: Raport
                    PLN
                    // Field annotation
                    ifdef::backend-html5[]
                    Opis:: opis
                    endif::[]
                    Autorzy:: Jan Nowak\
                    """
            ) + "\n\nPLN"
        );
        assertEquals(2, found.size(), found.toString());
        assertEquals(1, found.stream().filter(finding -> finding.replacement().isEmpty()).count());
        assertEquals(1, found.stream().filter(finding -> finding.replacement().equals(Optional.of("zł"))).count());
    }

    @Test
    void checksUnownedFieldSyntaxAsAuthoredText(@TempDir Path root) {
        List<Finding> found = findings(
            root, "[horizontal.source-fields]\nTytuł:: PLN\nifdef::backend-html5[]\nOpis:: opis\nendif::[]"
        );
        assertEquals(1, found.size(), found.toString());
        assertEquals(4, found.getFirst().span().startLine());
        assertEquals(9, found.getFirst().span().startColumn());
        assertEquals(Optional.of("zł"), found.getFirst().replacement());
    }

    @Test
    void checksAnAuthoredSourceLabelEvenWhenNoFieldsFollowIt(@TempDir Path root) {
        List<Finding> found = findings(root, "[bibliography]\n== Źródła\n\n. [[raport,Raport]]_Raport PLN_");
        assertEquals(1, found.size());
        assertEquals(Optional.of("zł"), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"PLN\"", "`PLN`", "https://example.org/PLN", "{currency}"})
    void preservesUnlocatedQuotedTechnicalAndUnsubstitutedFieldValues(String value, @TempDir Path root) {
        assertEquals(
            List.of(), findings(
                root, ":currency: PLN\n\n" + sourceRecord(
                    "Tytuł:: " + value + "\nifdef::backend-html5[]\nOpis:: opis\nendif::[]\nAutorzy:: Jan Nowak"
                )
            ), value
        );
    }

    @Test
    void preservesAQuotedSourceRecord(@TempDir Path root) {
        assertEquals(List.of(), findings(root, "[quote]\n____\n" + sourceRecord("Tytuł:: PLN") + "\n____"));
    }

    @Test
    @SneakyThrows
    void retainsIncludedWrappedFieldAndNoteCoordinates(@TempDir Path root) {
        Files.writeString(root.resolve("fields.adoc"), "Tytuł:: Raport\nPLN\n");
        Files.writeString(root.resolve("note.adoc"), "Uwaga.footnote:[Waluta:\nPLN.]\n");
        List<Finding> found = findings(root, "include::note.adoc[]\n\n" + sourceRecord("include::fields.adoc[]"));
        assertEquals(2, found.size(), found.toString());
        assertEquals(
            List.of(Path.of("fields.adoc"), Path.of("note.adoc")),
            found.stream().map(finding -> finding.span().path()).sorted().toList()
        );
        assertEquals(List.of(2, 2), found.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(List.of(1, 1), found.stream().map(finding -> finding.span().startColumn()).toList());
    }

    @Test
    @SneakyThrows
    void distinguishesRepeatedIncludesInsideAndOutsideCells(@TempDir Path root) {
        Files.writeString(root.resolve("amount.adoc"), "5000 PLN\n");
        List<Finding> found = findings(
            root, "[cols=\"a\"]\n|===\na|\ninclude::amount.adoc[]\n|===\n\ninclude::amount.adoc[]"
        );
        assertEquals(1, found.size());
        assertEquals(Path.of("amount.adoc"), found.getFirst().span().path());
        assertEquals(6, found.getFirst().span().startColumn());
    }

    private static String sourceRecord(String field) {
        return "[bibliography]\n== Źródła\n\n. [[raport,Raport]]_Raport_\n+\n[horizontal.source-fields]\n" + field;
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new CurrencyCode(), body);
    }
}
