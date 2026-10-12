package eu.ciechanowiec.adocent.fixture;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * An independently authored example with explicit expected finding locations.
 *
 * @param marked source text with each expected finding enclosed in error markers
 */
record MarkedExample(String marked) {

    private static final Pattern MARKERS = Pattern.compile("</?error>");

    private static final Pattern EXPECTED = Pattern.compile("<error>(.*?)</error>", Pattern.DOTALL);

    /**
     * Gives the actual source without expectation markers.
     *
     * @return the source the parser receives
     */
    String source() {
        return MARKERS.matcher(this.marked()).replaceAll("");
    }

    /**
     * Gives independently stated line and column locations in source order.
     *
     * @return the expected positions
     */
    List<List<Integer>> positions() {
        return EXPECTED.matcher(this.marked()).results().map(this::position).toList();
    }

    private List<Integer> position(MatchResult match) {
        String before = MARKERS.matcher(this.marked().substring(0, match.start())).replaceAll("");
        int line = Math.toIntExact(before.chars().filter(character -> character == '\n').count()) + 1;
        return List.of(line, before.length() - before.lastIndexOf('\n'));
    }
}
