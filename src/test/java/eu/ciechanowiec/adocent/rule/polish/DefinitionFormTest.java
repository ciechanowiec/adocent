package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

class DefinitionFormTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "(dalej: Spółka)|(Spółka)", "(dalej jako: Spółka)|(Spółka)",
            "(dalej \"Spółka\")|(Spółka)", "(dalej [U+201E]Spółka[U+201D])|(Spółka)",
            ", zwana dalej Spółką,|(Spółka)", ", zwany dalej Zarządem,|(Zarząd)",
            "(dalej: \"Spółka\")|(Spółka)", "(dalej jako: [U+201E]Spółka[U+201D])|(Spółka)",
            "(dalej: Qzorvex)|(Qzorvex)", "(dalej: Rada nadzorcza)|(Rada nadzorcza)",
            "(dalej: u.f.r.)|(u.f.r.)", ", zwaną dalej Grupą Kapitałową w Polsce,|(Grupa Kapitałowa w Polsce)",
            ", zwanym dalej Zarządem Spółki,|(Zarząd Spółki)", ", zwaną dalej Spółką Zależną,|(Spółka Zależna)",
            ", zwani dalej Wspólnikami,|(Wspólnicy)"
        }
    )
    void replacesRedundantFormsWithTheDictionaryName(
        @ConvertWith(CodePointText.class) String form, @ConvertWith(CodePointText.class) String expected,
        @TempDir Path root
    ) {
        List<Finding> found = findings(root, "ABC sp. z o.o. " + form + " działa.");
        assertEquals(1, found.size(), found.toString());
        assertEquals(Optional.of(expected), found.getFirst().replacement());
        assertEquals("ABC sp. z o.o. ".length() + 1, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"ABC sp. z o.o. (Spółka) działa.", "Kodeks cywilny (k.c.) reguluje umowy.",
            "Kodeks cywilny (art. 5).", "ABC sp. z o.o. (zob. niżej).", "Dalej opisano spółkę.",
            "ABC sp. z o.o. ` (dalej: Spółka) ` działa.", "\"ABC sp. z o.o. (dalej: Spółka) działa.\"",
            "[U+201E]ABC sp. z o.o. (dalej jako: Spółka) działa.[U+201D]",
            "[quote]\n____\nABC (dalej: Spółka).\n____", "[source,text]\n----\nABC (dalej: Spółka).\n----",
            "// ABC (dalej: Spółka).", "ABC (dalej:\n\nSpółka).", "* ABC (dalej:\n* Spółka).",
            "|===\n|ABC (dalej: |Spółka)\n|===", "ABC (dalej: `Spółka`).",
            "ABC (dalej: footnote:[Spółka])."}
    )
    void preservesCanonicalUnrelatedProtectedAndSeparateWording(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"ABC (dalej:\nSpółka).", "* ABC (dalej: Spółka).", "== ABC (dalej: Spółka)",
            "|===\n|ABC (dalej: Spółka)\n|===", "Uwaga.footnote:[ABC (dalej: Spółka).]",
            "ABC (dalej: *Spółka*).", "ABC (dalej: _Spółka_).", "ABC (dalej:[U+00A0]Spółka)."}
    )
    void readsEveryIndependentAuthoredOwnerAndEmphasizedName(
        @ConvertWith(CodePointText.class) String text, @TempDir Path root
    ) {
        assertEquals(1, findings(root, text).size(), text);
    }

    @Test
    void keepsActNotationAndTitleRequirementsIndependent(@TempDir Path root) {
        String body = "Kodeks cywilny (dalej: KC). Przepis art. 5 k.c. określa wyjątek.";
        assertEquals(Optional.of("(k.c.)"), findings(root, body).getFirst().replacement());
        List<Finding> acts = new LanguageText(root, Language.POLISH).checked(new ActAbbreviation(false), body);
        assertEquals(2, acts.size());
        assertTrue(acts.getLast().message().startsWith("Przed użyciem wprowadź 'k.c.'"));
        assertTrue(acts.getLast().message().contains("pełnym tytule"));
    }

    @Test
    @SneakyThrows
    void keepsPhysicalPositionsAcrossAnIncludedWrappedDefinition(@TempDir Path root) {
        Files.writeString(root.resolve("part.adoc"), "(dalej:\nSpółka) działa.\n");
        List<Finding> found = findings(root, "ABC sp. z o.o.\ninclude::part.adoc[]");
        assertEquals(1, found.size());
        assertEquals(Path.of("part.adoc"), found.getFirst().span().path());
        assertEquals(1, found.getFirst().span().startLine());
        assertEquals(1, found.getFirst().span().startColumn());
        assertEquals(2, found.getFirst().span().endLine());
    }

    @Test
    void sourceFieldsTitlesAndCitationQuotesKeepTheirExactWording(@TempDir Path root) {
        String body = """
            Tytuł _ABC (dalej: Spółka)_ pozostaje bez zmian.

            Tekst.footnote:[<<akt>>, strona 1: "+ABC (dalej: Spółka)+".]

            [bibliography]
            == Źródła

            . [[akt,Akt]]_ABC (dalej: Spółka)_
            [horizontal.source-fields]
            Tytuł:: ABC (dalej: Spółka)
            Typ:: Raport
            Nie zarchiwizowano:: książka
            """;
        assertEquals(List.of(), findings(root, body));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Osobami Bliskimi", "Spółce"})
    void asksForTheNominativeWhenDictionaryAgreementIsAmbiguous(String name, @TempDir Path root) {
        List<Finding> found = findings(root, "Uczestnicy, zwani dalej " + name + ", działają.");
        assertEquals(1, found.size());
        assertEquals(Optional.empty(), found.getFirst().replacement());
        assertTrue(found.getFirst().message().contains("mianowniku"));
    }

    private static List<Finding> findings(Path root, String body) {
        return new LanguageText(root, Language.POLISH).checked(new DefinitionForm(), body);
    }
}
