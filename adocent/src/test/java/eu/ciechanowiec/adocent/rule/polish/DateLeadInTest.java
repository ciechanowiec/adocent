package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DateLeadInTest {

    private static final String DATE = "3 czerwca 2020 r.";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {"z dnia 15 września 2000 r.|z 15 września 2000 r.",
            "z dnia 7 marca 2019 r.|z 7 marca 2019 r.", "z dnia 14 czerwca 2017 r.|z 14 czerwca 2017 r.",
            "z dnia 3 lutego 2026 r.|z 3 lutego 2026 r.", "od dnia 1 stycznia 2026 r.|od 1 stycznia 2026 r.",
            "do dnia 31 grudnia 2026 r.|do 31 grudnia 2026 r.", "Z dnia 3 czerwca 2020 r.|Z 3 czerwca 2020 r.",
            "Od dnia 3 czerwca 2020 roku|Od 3 czerwca 2020 roku", "Do dnia 3 marca|Do 3 marca",
            "OD DNIA 3 marca|Od 3 marca",
            "z dnia 3[U+00A0]czerwca[U+00A0]2020[U+00A0]r.|z 3[U+00A0]czerwca[U+00A0]2020[U+00A0]r."}
    )
    void removesOnlyTheRedundantLeadIn(
        @ConvertWith(CodePointText.class) String written, @ConvertWith(CodePointText.class) String expected,
        @TempDir Path root
    ) {
        List<Finding> found = findings(root, written);
        assertEquals(1, found.size(), written);
        assertEquals(Optional.of(expected), found.getFirst().replacement());
        assertEquals("Napisz '%s' zamiast '%s'.".formatted(expected, written), found.getFirst().message());
        assertEquals(written.length(), found.getFirst().span().endColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia",
            "września", "października", "listopada", "grudnia"}
    )
    void recognizesEachNamedMonthWithoutRequiringAYear(String month, @TempDir Path root) {
        assertEquals(
            Optional.of("do 3 " + month), findings(root, "do dnia 3 " + month + ".")
                .getFirst().replacement()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"3.06.2020 r.", "03.06.2020", "3/6/2020", "03-06-2020", "2020-06-03", "2020/6/3",
            "2020.6.3", "3/6/20", "3 czerwca 2020", "3 czerwca", "3 czerwca 20", "03 czerwca 2020 r."}
    )
    void preservesRecognizedDateNotationWithoutConvertingIt(String date, @TempDir Path root) {
        assertEquals(
            Optional.of("z " + date), findings(root, "Dokument z dnia " + date + ".")
                .getFirst().replacement()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== z dnia %s", "* z dnia %s", ".z dnia %s\n[example]\n====\nOpis.\n====",
            "Uwaga.footnote:[z dnia %s]", "[NOTE]\n====\nz dnia %s\n====", "NOTE: z dnia %s",
            "[.lang-la]\nz dnia %s", "[.lang-en]#z dnia %s#", "_z dnia %s_", "*z dnia %s*",
            "https://example.org[z dnia %s]", "|===\n|z dnia %s\n|===",
            "[format=csv]\n|===\nData\n\"z dnia %s\"\n|===", "[format=dsv]\n|===\nz dnia %s\n|==="}
    )
    void checksEveryAuthoredOwnerIncludingQuotedCsvCells(String template, @TempDir Path root) {
        assertEquals(1, findings(root, template.formatted(DATE)).size(), template);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"z 3 czerwca 2020 r.", "od 1 stycznia 2026 r.", "do 31 grudnia 2026 r.", "w ciągu dnia",
            "z dnia na dzień", "od dnia podpisania", "do dnia dzisiejszego", "z dnia nieznanego",
            "z dnia czerwca 2020", "z dnia 2020", "z dnia 2020-06", "z dnia 3 nieznanego 2020",
            "z dnia 3", "az dnia 3 czerwca", "z dniami 3 czerwca", "z dnia3 czerwca",
            "z dnia 3 czerwca 2020abc", "z dnia 3 czerwcabc", "z dnia 3 czerwca 20200",
            "z dnia\n\n3 czerwca", "* z dnia\n* 3 czerwca", "|===\n|z dnia |3 czerwca\n|===",
            "z dnia footnote:[3 czerwca]", "z footnote:[dnia 3 czerwca]",
            "z dnia `3 czerwca 2020 r.`", "`z dnia 3 czerwca 2020 r.`", "\"z dnia 3 czerwca\"",
            "'z dnia 3 czerwca'", "[U+201E]z dnia 3 czerwca[U+201D]", "[quote]\n____\nz dnia 3 czerwca\n____",
            "[source,text]\n----\nz dnia 3 czerwca\n----", "[.lang-en]\nz dnia 3 czerwca"}
    )
    void keepsMissingDatesProtectedWordingAndIndependentOwnersSeparate(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, body), body);
    }

    @Test
    void keepsTheWrittenDateMarkupIntact(@TempDir Path root) {
        List<Finding> found = findings(root, "Wyrok z dnia *3 czerwca* 2020 r.");
        assertEquals(1, found.size());
        assertEquals(Optional.of("z *3 czerwca* 2020 r."), found.getFirst().replacement());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"3 czerwca 2020 12:30", "3 czerwca 12:30", "3 czerwca 2020 r. 12:30", "2020-06-03T12:30"}
    )
    void keepsAFollowingClockTimeSeparateFromTheWrittenYear(String date, @TempDir Path root) {
        String written = "z dnia " + date;
        Finding found = findings(root, written).getFirst();
        assertEquals("z " + date, found.replacement().orElseThrow() + written.substring(found.span().endColumn()));
        assertFalse(found.replacement().orElseThrow().contains("12"));
    }

    @Test
    void givesNoEditWhenFormattingSplitsTheLeadIn(@TempDir Path root) {
        List<Finding> found = findings(root, "Wyrok *z* dnia 3 czerwca 2020 r.");
        assertEquals(1, found.size());
        assertEquals(Optional.empty(), found.getFirst().replacement());
    }

    @Test
    void checksCellNotesAndCitationLocatorsWithoutChangingQuotedEvidence(@TempDir Path root) {
        String body = "|===\n|z dnia " + DATE + " footnote:[od dnia " + DATE + "]\n|===\n\n"
            + "Zdanie.footnote:[<<akt>>, z dnia " + DATE + ": \"+do dnia " + DATE + "+\".]";
        List<Finding> found = findings(root, body);
        assertEquals(3, found.size(), found.toString());
        assertEquals(
            List.of("od " + DATE, "z " + DATE, "z " + DATE), found.stream()
                .map(finding -> finding.replacement().orElseThrow()).sorted().toList()
        );
    }

    @Test
    void checksInlineLanguageMarksInOrdinaryNotesAndLocators(@TempDir Path root) {
        String body = "Uwaga.footnote:[[.lang-en]#od dnia " + DATE + "#.]\n\n"
            + "Zdanie.footnote:[<<akt>>, [.lang-en]#z dnia " + DATE + "#: \"+do dnia " + DATE + "+\".]";
        assertEquals(2, findings(root, body).size());
    }

    @Test
    @SneakyThrows
    void retainsIncludedWrappedPhraseCoordinates(@TempDir Path root) {
        Files.writeString(root.resolve("date.adoc"), "Wyrok z dnia\n3 czerwca 2020 r.\n");
        Finding found = findings(root, "include::date.adoc[]").getFirst();
        assertEquals(Path.of("date.adoc"), found.span().path());
        assertEquals(1, found.span().startLine());
        assertEquals(7, found.span().startColumn());
        assertEquals(2, found.span().endLine());
        assertEquals(Optional.of("z\n" + DATE), found.replacement());
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new DateLeadIn(), body);
    }
}
