package eu.ciechanowiec.adocent.fixture;

import java.nio.file.Files;
import java.nio.file.Path;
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
 * <p>A name may lead through subdirectories of the archive directory. Two suffixes of one format are
 * written as identical bytes, and the project layout refuses identical files in one directory, so a
 * fixture that stages both keeps one of them in a subdirectory.
 *
 * @param workspace the directory the fixture was copied into
 */
record FixtureAssets(Path workspace) {

    private static final Path CARRIED = Path.of("src", "test", "resources", "sources");

    private static final String HELD = ".adocent/resources/sources/";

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
            Path target = directory.resolve(name);
            Files.createDirectories(target.getParent());
            Files.write(target, carried(name).orElseGet(() -> ArchivedFile.made(name)));
        }
    }

    /*
     * A carried source is read as it stands. Every carried source is a picture or a page-described
     * document, and the build passes over both of those as the binaries they are, so the bytes are
     * held here as bytes rather than as an encoding of themselves.
     */
    @SneakyThrows
    private static Optional<byte[]> carried(String name) {
        Path file = CARRIED.resolve(name);
        return Files.isRegularFile(file)
            ? Optional.of(Files.readAllBytes(file))
            : Optional.empty();
    }

    private static List<String> named(CharSequence written) {
        Matcher found = ASKED.matcher(written);
        return found.results().map(match -> match.group(NAME)).distinct().toList();
    }
}
