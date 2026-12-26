package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/**
 * The source-verification fixtures read against the extraction table they are owed for.
 *
 * <p>The specification tabulates a way of reading text for each filename suffix, and requires a
 * fixture of every one of them. What each reading produces is settled by the fixtures themselves,
 * which quote the wording their container carries and pass or fail on whether the quote is found.
 * What no fixture can settle by itself is whether the corpus still covers the whole table, because
 * a suffix that stops being exercised takes its own reading away with it and leaves every remaining
 * fixture passing. That is what is read here.
 *
 * <p>The archived sources of a fixture are named in the fixture text, under the resource directory
 * of the project or a subdirectory of it, so the suffixes the corpus exercises are read from the
 * documents rather than from the files a run generates for them. A fixture naming a source is the reason the file
 * exists.
 */
class ExtractionCoverageTest {

    private static final Path CORPUS = Path.of("src", "test", "resources", "fixtures", "Source");

    private static final Pattern ARCHIVED
        = Pattern.compile("\\.adocent/resources/sources/(?:[A-Za-z0-9-]+/)*[A-Za-z0-9-]+(\\.[a-z0-9]+)");

    private static final String DOCUMENT = ".adoc";

    @Test
    void archivesASourceOfEverySuffixTheSpecificationTabulates() {
        assertEquals(Set.of(), missing(), "The extraction table names a suffix no fixture archives");
    }

    /*
     * The table ends in a row for every suffix it does not name, and that row is a reading like any
     * other. A fixture archiving a suffix outside the table is therefore not a stray file: it is the
     * only thing that proves the reading of last resort is reached at all.
     */
    @Test
    void archivesASourceOfASuffixTheTableLeavesToTheReadingOfLastResort() {
        Set<String> tabulated = Set.copyOf(ArchiveFormats.suffixes());
        assertTrue(
            exercised().stream().anyMatch(suffix -> !tabulated.contains(suffix)),
            "No fixture archives a source of a suffix outside the extraction table"
        );
    }

    @Test
    void tabulatesEverySuffixOfTheTableJustOnce() {
        List<String> tabulated = ArchiveFormats.suffixes().stream().toList();
        assertTrue(tabulated.size() > 1, "The extraction table was read as holding nothing");
        assertEquals(tabulated.size(), Set.copyOf(tabulated).size());
    }

    private static Set<String> missing() {
        Set<String> exercised = exercised();
        return ArchiveFormats.suffixes().stream()
            .filter(suffix -> !exercised.contains(suffix))
            .collect(Collectors.toUnmodifiableSet());
    }

    @SneakyThrows(IOException.class)
    private static Set<String> exercised() {
        try (Stream<Path> written = Files.walk(CORPUS)) {
            return written.filter(path -> path.toString().endsWith(DOCUMENT))
                .map(ExtractionCoverageTest::read)
                .flatMap(text -> ARCHIVED.matcher(text).results().map(found -> found.group(1)))
                .collect(Collectors.toUnmodifiableSet());
        }
    }

    private static String read(Path document) {
        try {
            return Files.readString(document);
        } catch (IOException exception) {
            throw new IllegalStateException("The fixture %s cannot be read".formatted(document), exception);
        }
    }
}
