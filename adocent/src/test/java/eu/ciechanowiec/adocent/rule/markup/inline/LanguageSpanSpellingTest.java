package eu.ciechanowiec.adocent.rule.markup.inline;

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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How wording marked as written in another language is spelled.
 *
 * <p>The dictionary of the marked language reads the marked wording, in either direction, and a
 * language adocent has no dictionary for leaves the wording unread.
 */
class LanguageSpanSpellingTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The invoice header reads [.lang-pl]#Terminy płatności#.",
            "Examples are _31 August 2028_ and [.lang-pl]_31 sierpnia 2028 r._.",
            "The German label reads [.lang-de]#Zahlungsbedingungen#.",
            "[.lang-pl]\nNajemca płaci czynsz do dziesiątego dnia miesiąca."
        }
    )
    void acceptsCorrectlySpelledMarkedWording(String body) {
        assertEquals(List.of(), this.checked(body, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(strings = "The invoice header reads [.lang-pl]#Terminy płatnośći#.")
    void objectsToAMisspellingInPolishWording(String body) {
        assertEquals(1, this.checked(body, Language.ENGLISH).size(), body);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The sign reads \"[.lang-pl]#+Wstęp wolny+#\".",
            "The sign is Polish.footnote:sign[<<notice>>, page 1: \"[.lang-pl]#+Wstęp wolny+#\".]",
            "It opens.footnote:[<<notice>>, page 1: \"+recieve+\"; <<notice>>, page 2: \"[.lang-de]#+Eintrit+#\".]"
        }
    )
    void acceptsAQuoteSpelledRightInItsMarkedLanguage(String body) {
        assertEquals(List.of(), this.checked(body, Language.ENGLISH));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The sign is Polish.footnote:sign[<<notice>>, page 1: \"[.lang-pl]#+Wstemp wolny+#\".]",
            "It is Polish.footnote:[<<notice>>, page 1: \"+Open+\"; <<notice>>, page 2: \"[.lang-pl]#+Wstemp #5+#\".]",
            "The sign is Polish.footnote:sign[<<notice>>, page 1: \"[.lang-pl]#+1 + 1; Wstemp wolny+#\".]",
            "The sign is Polish.footnote:sign[<<notice>>, page 1: \"[.lang-pl]#+Napis \"Wstemp wolny\"+#\".]"
        }
    )
    void objectsToAMisspellingInAPolishQuote(String body) {
        List<Finding> found = this.checked(body, Language.ENGLISH);
        assertEquals(1, found.size(), body);
        assertEquals(body.indexOf("Wstemp") + 1, found.getFirst().span().startColumn());
    }

    @Test
    void objectsToAMisspellingInAnEnglishQuoteOfAPolishDocument() {
        String quoted = "Wstęp jest wolny.footnote:wstep[<<napis>>, s. 1: \"[.lang-en]#+Free %s+#\".]";
        assertEquals(1, this.checked(quoted.formatted("admision"), Language.POLISH).size());
        assertEquals(List.of(), this.checked(quoted.formatted("admission"), Language.POLISH));
    }

    @Test
    void leavesWholeParagraphSpellingToTheOriginalLanguageRules() {
        assertEquals(
            List.of(),
            this.checked("[.lang-pl]\nNajemca płaci czynsz do dziesiontego dnia miesiąca.", Language.ENGLISH)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = "Zakładka nazywa się [.lang-en]#Payment Datse#.")
    void objectsToAMisspellingInEnglishWordingOfAPolishDocument(String body) {
        assertEquals(1, this.checked(body, Language.POLISH).size(), body);
    }

    @SneakyThrows
    private List<Finding> checked(String body, Language language) {
        Path file = this.root.resolve(language == Language.POLISH ? "document.pl.adoc" : "document.adoc");
        Files.writeString(file, "= Document\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new LanguageSpanSpelling(new Vocabulary(Set.of())).findings(
            new DocumentParse(repository, repository.required(file), language).parsed()
        );
    }
}
