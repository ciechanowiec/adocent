package eu.ciechanowiec.adocent.fixture;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.SneakyThrows;

/**
 * The archived sources a fixture document asks to have beside it.
 *
 * <p>A source rule reads the file an entry was archived as, so a fixture about such a rule is only
 * half a fixture without that file. Which files to stage is asked for in a comment rather than read
 * out of the entries, because a fixture about an archive that is not there names a path in an entry
 * and wants no file at all, and only an explicit request tells that apart from a file forgotten.
 *
 * <p>A name the test resources carry is copied, and every other name is written by the generator its
 * suffix picks. Generating all that can be generated is what lets the corpus reach every suffix the
 * quote check reads while carrying only the few files no library here can write.
 *
 * @param workspace the directory the fixture was copied into
 */
record FixtureAssets(Path workspace) {

    private static final Path CARRIED = Path.of("src", "test", "resources", "sources");

    private static final String HELD = ".adocent/resources/sources/";

    private static final String ENCODED = ".base64";

    private static final Pattern ASKED = Pattern.compile(
        "^// adocent-fixture: source (\\S+)$", Pattern.MULTILINE
    );

    private static final int NAME = 1;

    /**
     * Puts every source the document asks for where the document says it is.
     *
     * @param written the text of the fixture document
     */
    @SneakyThrows
    void staged(CharSequence written) {
        Path directory = this.workspace().resolve(HELD);
        Files.createDirectories(directory);
        for (String name : named(written)) {
            Files.write(directory.resolve(name), carried(name).orElseGet(() -> ArchivedFile.made(name)));
        }
    }

    /*
     * A carried source is read as it stands unless it is carried encoded. Encoding one is what
     * lets the repository hold a source whose format the line-ending gate of the build reads as
     * text and would object to byte by byte, and the encoded form is a text file like any other.
     */
    @SneakyThrows
    private static Optional<byte[]> carried(String name) {
        Path file = CARRIED.resolve(name);
        if (Files.isRegularFile(file)) {
            return Optional.of(Files.readAllBytes(file));
        }
        Path encoded = CARRIED.resolve(name + ENCODED);
        return Files.isRegularFile(encoded)
            ? Optional.of(Base64.getMimeDecoder().decode(Files.readString(encoded)))
            : Optional.empty();
    }

    private static List<String> named(CharSequence written) {
        Matcher found = ASKED.matcher(written);
        return found.results().map(match -> match.group(NAME)).distinct().toList();
    }
}
