package eu.ciechanowiec.adocent.document.language;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class DocumentLanguageTest {

    @Test
    void readsAFileNamedWithThePolishSuffixAsPolish() {
        assertEquals(
            Language.POLISH, new DocumentLanguage(Path.of("docs", "README.pl.adoc"), Language.ENGLISH).chosen()
        );
    }

    @Test
    void readsAFileWithoutThatSuffixAsTheDefaultLanguage() {
        assertEquals(
            Language.ENGLISH, new DocumentLanguage(Path.of("docs", "README.adoc"), Language.ENGLISH).chosen()
        );
    }

    @Test
    void keepsAPolishDefaultForAFileWithoutTheSuffix() {
        assertEquals(Language.POLISH, new DocumentLanguage(Path.of("README.adoc"), Language.POLISH).chosen());
    }

    @Test
    void doesNotReadAFileMerelyContainingThatSuffixAsPolish() {
        assertEquals(Language.ENGLISH, new DocumentLanguage(Path.of("README.pl.adoc.adoc"), Language.ENGLISH).chosen());
    }
}
