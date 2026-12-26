package eu.ciechanowiec.adocent.document.engine;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What a document prints before its body: its title and its table of contents.
 *
 * <p>A book, and an article that asks for a title page, gives its title a page of its own, starts its
 * table of contents on the next page and its body on the page after the contents end. Any other
 * article sets its title at the head of the first page and runs its contents and body on below it.
 * The table of contents lists every section down to the depth toclevels states, two by default, at
 * one entry to a line.
 *
 * @param paged    whether the title, the contents and the body each start a page of their own
 * @param titled   whether the title is printed at all
 * @param contents whether the document prints a table of contents
 * @param entries  the sections the table of contents lists
 */
record FrontMatter(boolean paged, boolean titled, boolean contents, int entries) {

    private static final double TITLE = 60;

    private static final double CONTENTS_TITLE = 40;

    private static final double ENTRY = 18.6;

    private static final int DEFAULT_DEPTH = 2;

    private static final Pattern NO_TITLE = Pattern.compile("^:(?:notitle:|showtitle!:|!showtitle:)");

    /*
     * Reads the front matter off the resolved attributes, the expanded sources and the levels of the
     * sections of a document.
     */
    static FrontMatter of(Map<String, String> attributes, List<String> lines, List<Integer> levels) {
        int depth = Optional.ofNullable(attributes.get("toclevels")).filter(level -> level.matches("\\d+"))
            .map(Integer::parseInt).orElse(DEFAULT_DEPTH);
        return new FrontMatter(
            "book".equals(attributes.get("doctype")) || attributes.containsKey("title-page"),
            titled(lines),
            attributes.containsKey("toc"),
            Math.toIntExact(levels.stream().filter(level -> level <= depth).count())
        );
    }

    /*
     * Whether the document has a title and does not hide it. The parse that reads a document sets it
     * without a header of its own, which leaves notitle set whatever the document says, so whether
     * the document hides its title is read off its sources instead.
     */
    private static boolean titled(List<String> lines) {
        return lines.stream().anyMatch(line -> line.startsWith("= "))
            && lines.stream().noneMatch(line -> NO_TITLE.matcher(line).find());
    }

    /*
     * The whole pages the front matter takes before the body starts on a page of its own.
     */
    double pages() {
        if (!this.paged()) {
            return 0;
        }
        double listed = this.contents() ? Math.ceil(this.contentsHeight() / PageFlow.PAGE) : 0;
        return (this.titled() ? 1 : 0) + listed;
    }

    /*
     * The height the front matter takes at the head of the first page, when it shares that page with
     * the body.
     */
    double height() {
        if (this.paged()) {
            return 0;
        }
        return (this.titled() ? TITLE : 0) + (this.contents() ? this.contentsHeight() : 0);
    }

    private double contentsHeight() {
        return CONTENTS_TITLE + this.entries() * ENTRY;
    }
}
