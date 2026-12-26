package eu.ciechanowiec.adocent.host;

/**
 * What one call of Git answered.
 *
 * @param code   the exit code Git returned
 * @param output what Git wrote to standard output, read as UTF-8
 * @param errors what Git wrote to standard error, read as UTF-8
 */
public record GitReply(int code, String output, String errors) {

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
