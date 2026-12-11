package eu.ciechanowiec.adocent.rule.source.quote;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The verdict on every probe quote of every text-layer document of the PDF corpus, held against the verdicts
 * recorded in {@code outcomes.tsv}.
 *
 * <p>The corpus holds real documents as their publishers produced them, each with quotes taken from wording the
 * document is known to carry. A change to how a PDF is read or how a quote is compared moves some of these
 * verdicts, and the failure names each quote whose verdict moved, so the change is judged quote by quote. A change
 * that finds more quotes records its new verdicts in the file beside the change.
 *
 * <p>A document read through recognition is left out, because the models compute in floating point on whatever
 * processor runs them, and a verdict on a borderline line could then move with the machine rather than with a
 * change. Every other document is read by the library the build pins, so each verdict is the same wherever the
 * suite runs. What recognition reads in the scans of the corpus is held by the tests of the rendered pages.
 */
class PdfCorpusTest {

    private static final Path CORPUS = Path.of("src", "test", "resources", "pdf-corpus");

    private static final Path OUTCOMES = CORPUS.resolve("outcomes.tsv");

    private static final String TAB = "\t";

    @ParameterizedTest
    @MethodSource("documents")
    @SneakyThrows
    void reachesTheRecordedVerdictOnEveryProbeQuote(String document, @TempDir Path repository) {
        List<String> probes = Files.readAllLines(CORPUS.resolve(document + ".probes.txt"));
        SearchedSource searched = SearchedSource.of(
            CORPUS.resolve(document + ".pdf"), new RecognitionCache(new ProjectRepository(repository))
        );
        List<String> reached = IntStream.range(0, probes.size())
            .mapToObj(index -> verdict(document, index, searched.outcome(probes.get(index)))).toList();
        assertEquals(recorded(document), reached);
    }

    private static String verdict(String document, int index, QuoteOutcome outcome) {
        return String.join(TAB, document, String.valueOf(index + 1), outcome.name());
    }

    @SneakyThrows
    private static Stream<String> documents() {
        return Files.readAllLines(OUTCOMES).stream().map(line -> line.substring(0, line.indexOf(TAB))).distinct();
    }

    @SneakyThrows
    private static List<String> recorded(String document) {
        return Files.readAllLines(OUTCOMES).stream().filter(line -> line.startsWith(document + TAB)).toList();
    }
}
