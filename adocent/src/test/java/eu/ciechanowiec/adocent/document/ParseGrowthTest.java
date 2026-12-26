package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.expansion.SourceExpansion;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.scaling.TimeGrowth;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Reading a document takes time in proportion to the document, however often one of its elements
 * repeats.
 *
 * <p>The elements are written as briefly as they can be, so that the time each of them costs on its
 * own is small beside work over the whole document repeated for each of them, which is what these
 * tests would notice.
 */
class ParseGrowthTest {

    /*
     * Items enough for the shorter list to take some tens of milliseconds to read.
     */
    private static final int ITEMS = 100;

    /*
     * Listing blocks enough for the shorter document to take some tens of milliseconds to read.
     */
    private static final int LISTINGS = 600;

    @TempDir
    private Path root;

    @Test
    void readsOneLongOrderedListInLinearTime() {
        new TimeGrowth("Reading one long ordered list", ITEMS).assertLinear(
            (size, round) -> this.model(
                "list-%d-%d".formatted(size, round), size, item -> ". F%d %d".formatted(item, round)
            )
        );
    }

    @Test
    void readsManyListingBlocksInLinearTime() {
        new TimeGrowth("Reading many listing blocks", LISTINGS).assertLinear(
            (size, round) -> this.model(
                "listing-%d-%d".formatted(size, round), size,
                block -> "----%nvalue = %d + %d%n----".formatted(block, round)
            )
        );
    }

    /*
     * The native parse runs before the clock starts, so the time measured is the time of building the
     * model out of it, which is where work over the whole document repeated for every element would be.
     */
    @SneakyThrows
    private Runnable model(String name, int size, IntFunction<String> element) {
        Path file = this.root.resolve(name + ".adoc");
        Files.writeString(
            file, IntStream.range(0, size).mapToObj(element).collect(Collectors.joining("\n\n", "= Title\n\n", "\n"))
        );
        ProjectRepository repository = new ProjectRepository(this.root);
        SourceExpansion expansion = new SourceExpansion(repository, repository.required(file));
        Path relative = this.root.relativize(file);
        ParsedMarkup parsed = new MarkupParse(expansion.written().source(), relative, Map.of()).performed();
        DocumentModel model = new DocumentModel(expansion, parsed, Language.ENGLISH, relative);
        return model::built;
    }
}
