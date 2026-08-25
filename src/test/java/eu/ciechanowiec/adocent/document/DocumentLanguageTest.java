package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.registry.Language;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class DocumentLanguageTest {

    @Test
    void readsAFileNamedWithThePolishSuffixAsPolish() {
        assertEquals(
            Language.PL, new DocumentLanguage(Path.of("docs", "README.pl.adoc"), Language.EN).chosen()
        );
    }

    @Test
    void readsAFileWithoutThatSuffixAsTheDefaultLanguage() {
        assertEquals(
            Language.EN, new DocumentLanguage(Path.of("docs", "README.adoc"), Language.EN).chosen()
        );
    }

    @Test
    void keepsAPolishDefaultForAFileWithoutTheSuffix() {
        assertEquals(Language.PL, new DocumentLanguage(Path.of("README.adoc"), Language.PL).chosen());
    }

    @Test
    void doesNotReadAFileMerelyContainingThatSuffixAsPolish() {
        assertEquals(Language.EN, new DocumentLanguage(Path.of("README.pl.adoc.adoc"), Language.EN).chosen());
    }
}
