package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.html.LanguageAttributes;
import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LanguageAttributesTest {

    private static final String MARKED = """
        <em class="lang-en">due date</em>           | <em class="lang-en" lang="en">due date</em>
        <em class="lang-pl">termin płatności</em>   | <em class="lang-pl" lang="pl">termin płatności</em>
        <div class="paragraph lang-en"><p>Due.</p>  | <div class="paragraph lang-en" lang="en"><p>Due.</p>
        <div class="paragraph lang-pl"><p>Termin.</p> | <div class="paragraph lang-pl" lang="pl"><p>Termin.</p>
        <span class="lang-de">Frist</span>          | <span class="lang-de" lang="de">Frist</span>
        <span class="lang-pt-BR">prazo</span>       | <span class="lang-pt-BR" lang="pt-BR">prazo</span>
        <img src="a.png" class="lang-en"/>          | <img src="a.png" class="lang-en" lang="en"/>
        """;

    private static final String UNMARKED = """
        <em class="lang-en" lang="en-GB">colour</em>
        <em class="lang-pl" lang="pl-PL">kolor</em>
        <em class="slang-en">innit</em>
        <em class="lang-">nothing</em>
        <em class="lang-english">English</em>
        <em data-role="lang-pl">termin</em>
        <pre>&lt;em class="lang-en"&gt;due&lt;/em&gt;</pre>
        <code>&lt;span class="lang-pl"&gt;termin&lt;/span&gt;</code>
        <p>A lang-en word outside any tag.</p>
        """;

    private static final String POLISH_PAGE = """
        = Dokument
        :lang: de

        == Terminy

        Termin to [.lang-en]_due date_.

        [.lang-en]
        The due date is fixed.
        """;

    private static final String ENGLISH_PAGE = """
        = Document
        :lang: de

        == Due Dates

        The heading reads [.lang-pl]#Terminy płatności#.

        [.lang-pl]
        Terminy płatności podano w umowie.
        """;

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = MARKED)
    void declaresTheLanguageOfEachMarkedElement(String page, String declared) {
        assertEquals(declared, new LanguageAttributes(page).declared());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = UNMARKED)
    void leavesEverythingElseAsWritten(String page) {
        assertEquals(page, new LanguageAttributes(page).declared());
    }

    @Test
    void readsOnlyTheFirstLanguageRoleOfAnElement() {
        assertEquals(
            "<span class=\"lang-en lang-pl\" lang=\"en\">x</span>",
            new LanguageAttributes("<span class=\"lang-en lang-pl\">x</span>").declared()
        );
    }

    @Test
    void declaresAnEnglishPassageOnAPolishPage(@TempDir Path root) {
        String html = rendered(root, "document.pl.adoc", POLISH_PAGE);
        assertTrue(html.contains("<html lang=\"pl\">"));
        assertTrue(html.contains("<em class=\"lang-en\" lang=\"en\">due date</em>"));
        assertTrue(html.contains("<div class=\"paragraph lang-en\" lang=\"en\">"));
    }

    @Test
    void declaresAPolishPassageOnAnEnglishPage(@TempDir Path root) {
        String html = rendered(root, "document.adoc", ENGLISH_PAGE);
        assertTrue(html.contains("<html lang=\"en\">"));
        assertTrue(html.contains("<span class=\"lang-pl\" lang=\"pl\">Terminy płatności</span>"));
        assertTrue(html.contains("<div class=\"paragraph lang-pl\" lang=\"pl\">"));
    }

    @SneakyThrows
    private static String rendered(Path root, String name, String source) {
        SafePath input = ConvertWorkspace.at(root).written(name, source);
        new ConversionRun(ProjectRuleSet.of(root), input).produced(Set.of(OutputFormat.HTML), OutputPlacement.beside());
        return Files.readString(root.resolve(name.substring(0, name.length() - ".adoc".length()) + ".html"));
    }
}
