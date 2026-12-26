package eu.ciechanowiec.adocent.rule.polish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.CodePointText;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.converter.ConvertWith;
import org.junit.jupiter.params.provider.ValueSource;

class DefinedTermsTest {

    @ParameterizedTest
    @ValueSource(
        strings = {"ABC sp. z o.o. z siedzibą w Krakowie (Spółka).", "ABC sp. z o.o. (Spółka).",
            "ABC\n(Spółka).", "* ABC (Spółka).", "|===\n|ABC (Spółka)\n|===",
            "Uwaga.footnote:[ABC (Spółka).]"}
    )
    void recognizesDirectNamesWithoutMatchingTheirLetters(String body, @TempDir Path root) {
        DefinedTerms names = DefinedTerms.of(parsed(root, body));
        assertEquals(List.of("Spółka"), names.names());
        assertTrue(names.masked("Spółka Spółki Spółce Spółkę Spółką Spółek Spółkom Spółkami Spółkach").isBlank());
        assertEquals("spółka spółki", names.masked("spółka spółki"));
        assertEquals("SPÓŁKA SPółKa Spółka1", names.masked("SPÓŁKA SPółKa Spółka1"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"(Spółka)", "ABC. (Spółka)", "ABC\n\n(Spółka)", "* ABC\n* (Spółka)",
            "|===\n|ABC |(Spółka)\n|===", "ABC `(Spółka)`", "`ABC (Spółka)`",
            "\"ABC (Spółka)\"", "[U+201E]ABC (Spółka)[U+201D]", "ABC (dalej: Spółka)",
            "ABC (art. 5)", "ABC (zob. niżej)", "ABC footnote:[(Spółka)]",
            "[quote]\n____\nABC (Spółka)\n____", "[source,text]\n----\nABC (Spółka)\n----",
            "ABC `opis` (Spółka)", "ABC \"opis\" (Spółka)", "ABC (SPÓŁKA)"}
    )
    void excludesOtherParenthesesAndProtectedOrSeparateOwners(
        @ConvertWith(CodePointText.class) String body, @TempDir Path root
    ) {
        assertEquals(List.of(), DefinedTerms.of(parsed(root, body)).names(), body);
    }

    @Test
    void preservesTheExactCaseOfMultiwordNamesAndTheirInflections(@TempDir Path root) {
        DefinedTerms names = DefinedTerms.of(parsed(root, "ABC (Rada nadzorcza)."));
        assertTrue(names.masked("Rady nadzorczej").isBlank());
        assertEquals("rada nadzorcza", names.masked("rada nadzorcza"));
        assertEquals("Rada Nadzorcza", names.masked("Rada Nadzorcza"));
        assertEquals("Rada, nadzorcza", names.masked("Rada, nadzorcza"));
        assertEquals("Rada\n\nniezależna", names.masked("Rada\n\nniezależna"));
        DefinedTerms acronym = DefinedTerms.of(parsed(root, "ABC (Rada UE)."));
        assertTrue(acronym.masked("Rady UE").isBlank());
        assertEquals("Rady Ue", acronym.masked("Rady Ue"));
    }

    @Test
    void headingsPreserveDefinedInflectionsButJudgeUnrelatedCapitals(@TempDir Path root) {
        HeadingSentenceCase rule = new HeadingSentenceCase(new Vocabulary(Set.of()));
        String introduction = "ABC sp. z o.o. (Spółka).\n\n";
        assertEquals(
            List.of(), new LanguageText(root, Language.POLISH).checked(rule, introduction + "== Umowy Spółki")
        );
        assertEquals(
            1, new LanguageText(root, Language.POLISH).checked(rule, introduction + "== Nowe Umowy Spółki").size()
        );
        assertEquals(1, new LanguageText(root, Language.POLISH).checked(rule, "== Umowy Spółki").size());
    }

    @Test
    void definedNamesNeverWaiveIndependentLegalExpressionChecks(@TempDir Path root) {
        String body = "Zasada odpowiedzialności (Bona fide). Działanie Bona fide trwa.";
        assertEquals(
            2, new LanguageText(root, Language.POLISH).checked(new LegalLatin(new Vocabulary(Set.of())), body).size()
        );
    }

    @Test
    void exactSourceTitlesAndFieldsNeverEstablishDefinitions(@TempDir Path root) {
        String body = """
            Tytuł _ABC (Spółka)_ pozostaje bez zmian.

            [bibliography]
            == Źródła

            . [[akt,Akt]]_ABC (Spółka)_
            [horizontal.source-fields]
            Tytuł:: ABC (Spółka)
            Typ:: Raport
            Nie zarchiwizowano:: książka
            """;
        assertEquals(List.of(), DefinedTerms.of(parsed(root, body)).names());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String body) {
        Path input = root.resolve("document.pl.adoc");
        Files.writeString(input, "= Dokument\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), Language.POLISH).parsed();
    }
}
