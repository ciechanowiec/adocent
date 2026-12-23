package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * How a date in wording marked as written in another language is read.
 */
class MarkedDateFormatTest {

    @TempDir
    private Path root;

    @Test
    void acceptsAPolishDateMarkedAsPolishInAnEnglishDocument() {
        assertEquals(
            List.of(), this.checked("Examples are _31 August 2028_ and [.lang-pl]_31 sierpnia 2028 r._ in Polish.")
        );
    }

    @Test
    void readsAMarkedDateWithTheNotationOfItsLanguage() {
        List<Finding> found = this.checked("The Polish form is [.lang-pl]#2028-08-31#.");
        assertEquals(1, found.size());
        assertTrue(found.getFirst().message().contains("Polish"), found.getFirst().message());
    }

    @Test
    void keepsTheDateOfAQuoteAsItsSourceWritesIt() {
        String quoted = "It opens then.footnote:sign[<<notice>>, page 1: \"[.lang-pl]#+Otwarcie 2028-08-31+#\".]";
        assertEquals(List.of(), this.checked(quoted));
        assertEquals(1, this.checked(quoted + " The Polish form is [.lang-pl]#2028-08-31#.").size());
    }

    @SneakyThrows
    private List<Finding> checked(String body) {
        Path file = this.root.resolve("document.adoc");
        Files.writeString(file, "= Document\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DateFormat().findings(
            new DocumentParse(repository, repository.required(file), Language.ENGLISH).parsed()
        );
    }
}
