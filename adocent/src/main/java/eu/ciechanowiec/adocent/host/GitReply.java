package eu.ciechanowiec.adocent.host;

import java.util.List;
import java.util.stream.IntStream;

/**
 * What one call of Git answered.
 *
 * @param code   the exit code Git returned
 * @param output what Git wrote to standard output, read as UTF-8
 * @param errors what Git wrote to standard error, read as UTF-8
 */
public record GitReply(int code, String output, String errors) {

    /**
     * Splits an answer whose fields each end with a zero byte, the form Git gives paths in unchanged.
     *
     * @param width how many fields Git writes about one path
     * @return the fields of each record, in the order Git wrote them
     */
    public List<List<String>> records(int width) {
        List<String> fields = List.of(this.output().split("\0", -1));
        return IntStream.iterate(0, start -> start + width < fields.size(), start -> start + width)
            .mapToObj(start -> fields.subList(start, start + width)).toList();
    }

    /**
     * A diagnostic is one line, and Git explains a refusal over several, closing with the line that
     * names it, such as the fatal one. The last line that says anything is the one kept.
     *
     * @return the last line Git wrote on its error output, or the code it returned when it wrote none
     */
    public String reason() {
        return this.errors().lines()
            .map(String::strip)
            .filter(line -> !line.isEmpty())
            .reduce((_, second) -> second)
            .orElse("Git returned %d".formatted(this.code()));
    }
}
