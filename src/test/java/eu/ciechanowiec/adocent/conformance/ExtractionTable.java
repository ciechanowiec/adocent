package eu.ciechanowiec.adocent.conformance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;

/**
 * The suffixes the specification tabulates against the text the quote check reads out of them.
 *
 * <p>The table is read out of the specification rather than restated here, because a reading that
 * carried its own list of suffixes would answer a question about that list. A suffix added to the
 * table is then owed a fixture from the moment it is written down, and a suffix dropped from the
 * table stops being owed one, without either move needing a second edit in the test corpus.
 *
 * <p>Only the first cell of a row is searched. The second cell names tools and parts by their own
 * written names, and a reading of the whole row would collect whatever of those happens to be
 * written with a leading dot.
 */
record ExtractionTable() {

    private static final Path SPECIFICATION = Path.of("README.adoc");

    private static final String HEADER = "|Suffix |Text used by the quote check";

    private static final String CLOSING = "|===";

    private static final String CELL = "|";

    private static final Pattern SUFFIX = Pattern.compile("`(\\.[a-z0-9]+)`");

    /**
     * Names every suffix the table tabulates.
     *
     * @return the suffixes, in the order the table writes them
     */
    Set<String> suffixes() {
        return this.rows().stream()
            .map(ExtractionTable::first)
            .flatMap(cell -> SUFFIX.matcher(cell).results().map(found -> found.group(1)))
            .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /*
     * The rows between the header of the table and the line that closes it. The header is searched
     * for by the wording it is written with, so that a table added above this one in the
     * specification is not mistaken for it.
     */
    @SneakyThrows(IOException.class)
    private List<String> rows() {
        List<String> lines = Files.readAllLines(SPECIFICATION).stream().map(String::strip).toList();
        List<String> section = lines.subList(lines.indexOf(HEADER), lines.size());
        List<String> opened = section.subList(1, section.size());
        return List.copyOf(opened.subList(0, opened.indexOf(CLOSING)));
    }

    /*
     * The first cell of a row, which is the part between the opening separator and the one that
     * opens the cell beside it.
     */
    private static String first(String row) {
        String opened = row.strip().substring(CELL.length());
        int beside = opened.indexOf(CELL);
        return beside < 0 ? opened : opened.substring(0, beside);
    }
}
