package eu.ciechanowiec.adocent.fixture;

import eu.ciechanowiec.adocent.api.RuleId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.jspecify.annotations.NonNull;

/**
 * One fixture of the structure group, addressed by the file it is written in.
 *
 * <p>A fixture is one document and the findings the rule it belongs to is expected to raise over it,
 * and the two are found from the same path: the directory names the rule, the file name names which
 * of the four required fixtures it is, and the expected findings stand beside it under the same
 * name. Addressing them this way is what lets the corpus be enumerated rather than listed.
 *
 * @param source the document the fixture is written in
 */
record RuleFixture(Path source) {

    static final Path ROOT = Path.of("src", "test", "resources", "fixtures", "Structure");

    private static final String GROUP = "Structure";

    private static final String DOCUMENT = ".adoc";

    private static final String EXPECTED = ".expected.json";

    /*
     * How far the directory naming the rule stands from the end of the path of a fixture: the
     * file itself is the last name, and the directory it sits in is the one before that.
     */
    private static final int RULE_DIRECTORY = 2;

    /**
     * Gives every fixture of the group, in a stable order.
     *
     * @return the fixtures, ordered by the path they are written at
     */
    @SneakyThrows
    static List<RuleFixture> all() {
        try (Stream<Path> found = Files.walk(ROOT)) {
            return found.filter(path -> path.toString().endsWith(DOCUMENT))
                .sorted(Comparator.comparing(Path::toString))
                .map(RuleFixture::new)
                .toList();
        }
    }

    /**
     * Gives the rule the fixture is about.
     *
     * @return the rule ID the directory of the fixture names
     */
    RuleId rule() {
        return RuleId.of(GROUP, this.ruleName());
    }

    /**
     * Gives the name of the rule the fixture is about.
     *
     * @return the name of the directory the fixture is written in
     */
    String ruleName() {
        Path path = this.source();
        return path.getName(path.getNameCount() - RULE_DIRECTORY).toString();
    }

    /**
     * Gives which of the four required fixtures this one is.
     *
     * @return the file name of the fixture, without the extension
     */
    String kind() {
        String name = this.source().getFileName().toString();
        return name.substring(0, name.length() - DOCUMENT.length());
    }

    /**
     * Gives the findings the fixture expects, as they are written beside it.
     *
     * @return the text of the expected findings file
     */
    String expected() {
        Path beside = this.source().resolveSibling(this.kind() + EXPECTED);
        try {
            return Files.readString(beside);
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(beside), exception);
        }
    }

    @Override
    @NonNull
    public String toString() {
        return "%s/%s/%s".formatted(GROUP, this.ruleName(), this.kind());
    }
}
