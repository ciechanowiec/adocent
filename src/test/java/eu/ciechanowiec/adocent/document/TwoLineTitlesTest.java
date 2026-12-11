package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.line.TwoLineTitles;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedHeading;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Which lines of a document hold a section title written over an underline, read as Asciidoctor reads
 * them.
 *
 * <p>Every reading is stated twice: by the lines the reading finds and by the sections the parser
 * builds from the same document, so a reading that departs from the parser fails here rather than in
 * a rule that trusts it. The document title stands on the first line of each document, and the body
 * starts on the third.
 */
class TwoLineTitlesTest {

    private static final String HEADER = "= Document\n\n";

    @ParameterizedTest
    @MethodSource("readings")
    void readsTheTitlesTheParserBuildsSectionsFrom(
        String body, Map<Integer, Integer> levels, Set<Integer> sections, @TempDir Path root
    ) {
        Fixtures fixtures = new Fixtures(root);
        assertEquals(levels, new TwoLineTitles(fixtures.sources(HEADER + body)).levels(), body);
        Set<Integer> parsed = fixtures.parsed("plain.adoc", HEADER + body, Language.ENGLISH).facts().headings()
            .stream().map(ParsedHeading::position).filter(position -> position > 1)
            .collect(Collectors.toUnmodifiableSet());
        assertEquals(sections, parsed, body);
    }

    @ParameterizedTest
    @MethodSource("titledLines")
    void readsTheLineUnderEachTitleAsItsUnderline(
        String body, Map<Integer, Integer> levels, @TempDir Path root
    ) {
        Set<Integer> underlines = levels.keySet().stream().map(line -> line + 1)
            .collect(Collectors.toUnmodifiableSet());
        assertEquals(underlines, new TwoLineTitles(new Fixtures(root).sources(HEADER + body)).underlines(), body);
    }

    /*
     * Each reading names the body, the level of every title written over an underline under the
     * number of its line, and the lines the parser builds a section from. The two agree except where
     * a title is discrete, which the parser builds no section from, and where a title stands on one
     * line, which is no concern of this reading.
     */
    private static Stream<Arguments> readings() {
        return Stream.of(
            titled("NAME\n----\nSub\n~~~\nDeeper\n^^^^^^\nDeepest\n+++++++\n\nText.\n", 3, 2, 5, 3, 7, 4, 9, 5),
            titled("NAME\n---\n\nWords\n------\n\nText.\n", 3, 2, 6, 2),
            titled("NAME\n------\ncode\n------\n\nText.\n"),
            titled("Some words here.\nNAME\n----\ncode\n----\n"),
            titled("[source]\n--------\ncode\n--------\n"),
            titled("A paragraph line.\n----\ncode\n----\n"),
            titled("[[name]]\nNAME\n----\n\nText.\n", 4, 2),
            titled("----\ncode\n----\nNAME\n----\n\nText.\n", 6, 2),
            titled("====\n\nNAME\n----\ncode\n----\n====\n"),
            titled(".Caption\n--------\ncode\n--------\n"),
            titled("// Note\n-------\ncode\n-------\n"),
            titled(". Item\n+\nNAME\n----\ncode\n----\n"),
            titled(". Item\n\nNAME\n----\n\nText.\n", 5, 2),
            titled("Go\n--\n\nText.\n", 3, 2),
            Arguments.of("[discrete]\nIntro\n-----\n\nNAME\n----\n\nText.\n", levels(4, 2, 7, 2), Set.of(7)),
            Arguments.of("== Name\n-------\ncode\n-------\n", Map.of(), Set.of(3))
        );
    }

    /*
     * The same readings without the sections the parser builds, which the underline of a title does
     * not depend on.
     */
    private static Stream<Arguments> titledLines() {
        return readings().map(Arguments::get).map(reading -> Arguments.of(reading[0], reading[1]));
    }

    private static Arguments titled(String body, int... pairs) {
        Map<Integer, Integer> levels = levels(pairs);
        return Arguments.of(body, levels, levels.keySet());
    }

    private static Map<Integer, Integer> levels(int... pairs) {
        return Stream.iterate(0, index -> index < pairs.length, index -> index + 2)
            .collect(Collectors.toUnmodifiableMap(index -> pairs[index], index -> pairs[index + 1]));
    }
}
