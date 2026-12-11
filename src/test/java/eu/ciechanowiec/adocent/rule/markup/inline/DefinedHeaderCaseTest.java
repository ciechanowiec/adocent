package eu.ciechanowiec.adocent.rule.markup.inline;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DefinedHeaderCaseTest {

    private static final ParagraphHeaderCase RULE = new ParagraphHeaderCase(new Vocabulary(Set.of()));

    @Test
    void paragraphHeadersPreserveInflectedDefinedNames(@TempDir Path root) {
        String body = "ABC sp. z o.o. (Spółka).\n\n. *Umowy Spółki*\n+\nDokument opisuje warunki.";
        assertEquals(List.of(), new LanguageText(root, Language.POLISH).checked(RULE, body));
        assertEquals(
            1, new LanguageText(root, Language.POLISH).checked(RULE, body.replace("Umowy Spółki", "Nowe Umowy Spółki"))
                .size()
        );
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void ordinaryHeadersKeepTheirCaseContractInBothLanguages(boolean polish, @TempDir Path root) {
        String body = polish ? "ABC (Spółka).\n\n. *Umowy klienta*\n+\nDokument opisuje warunki."
            : "ABC (Company).\n\n. *Customer contracts*\n+\nThe document explains the terms.";
        List<Finding> found = new LanguageText(root, polish ? Language.POLISH : Language.ENGLISH).checked(RULE, body);
        assertEquals(List.of(), found);
    }

    /*
     * A link to a defined name in the middle of a sentence shows the case its author chose for the
     * name, in either language. A link opening its sentence shows the case of its position, and a link
     * to a section shows the case of the section's title. A link without its own label writes no name,
     * and a name in a label ends where anything but one space separates two words.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|Klient przestrzega xref:#regulamin[Regulaminu].|0",
            "POLISH|xref:#regulamin[Regulaminu] przestrzega klient.|1",
            "POLISH|Klient przestrzega xref:#zasady[Regulaminu].|1",
            "ENGLISH|The board sets the xref:#regulamin[Approved Budget].|0",
            "ENGLISH|xref:#regulamin[Approved Budget] limits spending.|1",
            "ENGLISH|The board sets the xref:#zasady[Approved Budget].|1",
            "POLISH|Klient przestrzega <<regulamin>>.|1",
            "POLISH|Klient przestrzega xref:#regulamin[].|1",
            "POLISH|Klient przestrzega xref:#regulamin[Regulaminu, Cennika].|0",
            "ENGLISH|The board sets the <<regulamin>>.|1",
            "ENGLISH|The board sets the xref:#regulamin[].|1",
            "ENGLISH|The board sets the xref:#regulamin[Approved Budget, Rules].|0"
        }
    )
    void headersKeepTheCapitalsOfLinkedDefinedNames(Language language, String use, int expected, @TempDir Path root) {
        boolean polish = language == Language.POLISH;
        String name = polish ? "Regulaminu" : "Approved Budget";
        String definition = polish ? "[[regulamin]]_Regulamin_ to ten dokument."
            : "An [[regulamin]]_Approved Budget_ is a spending limit.";
        String header = polish ? ". *Zakres %s*\n+\nDokument opisuje warunki."
            : ". *Changes to the %s*\n+\nThe board decides.";
        String section = polish ? "[[zasady]]\n== Zasady\n\nTekst sekcji."
            : "[[zasady]]\n== Rules\n\nThe section text.";
        String body = String.join("\n\n", definition, use, header.formatted(name), section);
        List<Finding> found = new LanguageText(root, language).checked(RULE, body);
        assertEquals(expected, found.size(), found.toString());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void fakeQuotedDefinitionsDoNotLicenseHeaderCapitals(boolean polish, @TempDir Path root) {
        String body = polish ? "\"ABC (Spółka)\".\n\n. *Umowy Spółki*\n+\nDokument opisuje warunki."
            : "\"ABC (Company)\".\n\n. *Customer Company*\n+\nThe document explains the terms.";
        List<Finding> found = new LanguageText(root, polish ? Language.POLISH : Language.ENGLISH).checked(RULE, body);
        assertEquals(1, found.size(), found.toString());
    }
}
