package eu.ciechanowiec.adocent.convert.docx.writer;

import lombok.experimental.UtilityClass;

/**
 * The tabs of a DocBook source, expanded into spaces before the source is read.
 *
 * <p>A tab stops every four columns of its line, counted in characters of the source as it stands,
 * markup included, so a tab is as wide as the source shows it. The expansion happens before the
 * source is parsed, which is where the writer of the raw archive the corrections expect expands it,
 * and it is why a tab in the lines of a verse becomes the spaces it stands for.
 */
@UtilityClass
final class TabStops {

    private static final int WIDTH = 4;

    private static final int TAB = '\t';

    private static final int LINE_END = '\n';

    /**
     * Expands every tab of a source into spaces up to its next stop.
     *
     * @param source the source
     * @return the source without tabs
     */
    static String expanded(String source) {
        if (source.indexOf(TAB) < 0) {
            return source;
        }
        StringBuilder expanded = new StringBuilder(source.length());
        int column = 0;
        for (int character : source.codePoints().toArray()) {
            column = appended(expanded, character, column);
        }
        return expanded.toString();
    }

    private static int appended(StringBuilder expanded, int character, int column) {
        if (character == TAB) {
            int width = WIDTH - column % WIDTH;
            expanded.repeat(' ', width);
            return column + width;
        }
        expanded.appendCodePoint(character);
        return character == LINE_END ? 0 : column + 1;
    }
}
