package eu.ciechanowiec.adocent.document.expansion;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.TextFile;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The text of one file an expansion reads, the input or a file it includes.
 *
 * <p>A byte order mark opening a file marks its encoding and isn't text of its first line, so it is
 * taken off, as Asciidoctor takes it off every file it reads. Left in place, the mark would stand
 * before the first character of an included file, where a heading opening that file reads as a line
 * of a paragraph.
 *
 * @param file the file to read
 */
record IncludedText(Path file) {

    private static final String BYTE_ORDER_MARK = Character.toString(0xFEFF);

    /**
     * Reads every line of the file as UTF-8 text, without the byte order mark that may open it.
     *
     * @return the lines, in the order they were written
     * @throws FailedRunException when the file is missing, may not be read, or is not UTF-8 text
     */
    List<String> lines() {
        List<String> read = new TextFile("file", this.file()).lines();
        return IntStream.range(0, read.size())
            .mapToObj(index -> index == 0 ? unmarked(read.getFirst()) : read.get(index))
            .toList();
    }

    private static String unmarked(String first) {
        return first.startsWith(BYTE_ORDER_MARK) ? first.substring(BYTE_ORDER_MARK.length()) : first;
    }
}
