package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The adocent source repository is itself a project repository, so its own controlled files have to
 * carry the bytes the JAR ships. A drift here would mean the guideline or the schema a reader sees in
 * this repository is not the one adocent writes into anyone else's.
 */
class RepositoryOwnControlledFilesTest {

    @ParameterizedTest
    @ValueSource(
        strings = {
            ".editorconfig",
            ".gitattributes",
            "README-guideline-writing.adoc",
            ".adocent/adocent.schema.json"
        }
    )
    void matchesTheInitializationResourceByteForByte(String relative) {
        Path own = Path.of("").toAbsolutePath().resolve(relative);
        assertTrue(new InitializationResource(relative).matches(own), relative);
    }
}
