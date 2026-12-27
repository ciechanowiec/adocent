package eu.ciechanowiec.adocent.host.guarded;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The content of one {@code .editorconfig} file.
 *
 * <p>A line that is no comment, no section heading, and no setting says nothing, as the EditorConfig
 * specification has it.
 *
 * @param lines the lines that say something, without the white space around them
 */
record EditorFile(List<String> lines) {

    private static final char ASSIGNMENT = '=';

    EditorFile {
        lines = lines.stream().map(String::strip)
            .filter(line -> !line.isEmpty() && line.charAt(0) != '#' && line.charAt(0) != ';').toList();
    }

    /**
     * Says whether the file ends the search for further files in the directories above it.
     *
     * @return whether the file declares itself the topmost one before its first section
     */
    boolean topmost() {
        return this.lines().stream().takeWhile(line -> !heading(line)).filter(EditorFile::setting)
            .anyMatch(line -> "root".equals(name(line)) && "true".equals(value(line)));
    }

    /**
     * Gives the settings of every section that applies to a file. A later section decides over an earlier one.
     *
     * @param path the path of the file, relative to the directory of this one
     * @return the values by name, both in lower case
     */
    Map<String, String> settings(String path) {
        int[] headings = IntStream.range(0, this.lines().size()).filter(index -> heading(this.lines().get(index)))
            .toArray();
        return IntStream.range(0, headings.length).filter(section -> this.pattern(headings[section]).matches(path))
            .mapToObj(
                section -> this.lines().subList(
                    headings[section] + 1,
                    section + 1 < headings.length ? headings[section + 1] : this.lines().size()
                )
            ).flatMap(List::stream).filter(EditorFile::setting)
            .collect(Collectors.toMap(EditorFile::name, EditorFile::value, (_, later) -> later));
    }

    private EditorPattern pattern(int heading) {
        String line = this.lines().get(heading);
        return new EditorPattern(line.substring(1, line.length() - 1));
    }

    private static boolean heading(String line) {
        return line.startsWith("[") && line.endsWith("]");
    }

    private static boolean setting(String line) {
        return line.indexOf(ASSIGNMENT) > 0;
    }

    private static String name(String line) {
        return line.substring(0, line.indexOf(ASSIGNMENT)).strip().toLowerCase(Locale.ROOT);
    }

    private static String value(String line) {
        return line.substring(line.indexOf(ASSIGNMENT) + 1).strip().toLowerCase(Locale.ROOT);
    }
}
