package eu.ciechanowiec.adocent.rule.source;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Titles of cited works inside the body of an ordinary footnote.
 *
 * <p>A footnote that cites a work outside the document's bibliography names it by its exact title,
 * written in italics or quotation marks, and follows it with the bibliographic details. Those
 * characters belong to the source, so the author cannot change a dash or a semicolon in them without
 * misquoting it. A span counts as such a title only where a reference places one: at the start of the
 * body or after a comma, colon or period, and followed by a comma, period, colon, semicolon, parenthesis,
 * bracket or the end of the body. The span may be the whole text of a link. Italics or quotation
 * marks inside a sentence of the note keep their characters checked, as does everything around the
 * title.
 *
 * @param body the footnote body as originally written
 */
record CitedTitles(String body) {

    private static final String SPAN = "(?<![\\p{L}\\p{N}_\\\\])__(?=\\S)(?:(?!__)[^\\n])+?(?<=\\S)__(?!_)"
        + "|(?<![\\p{L}\\p{N}_\\\\])_(?=\\S)[^\\n]*?(?<=\\S)_(?![\\p{L}\\p{N}_])"
        + "|\"`(?:(?!`\")[^\\n])+`\""
        + "|\"(?=[^\\s\"`])[^\"\\n]*?(?<=[^\\s\"`])\"";

    private static final Pattern TITLE = Pattern.compile(SPAN);

    private static final Pattern LINKED = Pattern.compile(
        "(?:link:[^\\s\\[]+|(?<![\\p{L}\\p{N}])(?:https?|ftp)://[^\\s\\[]+)\\[(" + SPAN + ")\\^?]"
    );

    private static final Pattern BEFORE = Pattern.compile("(?:^|[,:.])\\s*+$");

    private static final Pattern AFTER = Pattern.compile("^\\s*+(?:$|[,.:;(\\[])");

    /**
     * Blanks each cited title in a same-length view of the body.
     *
     * @param wording the body's authored wording view, position for position the body
     * @return the view with every cited title blanked
     */
    String masked(String wording) {
        StringBuilder masked = new StringBuilder(wording);
        this.titles().stream().filter(this::cited).forEach(
            title -> masked.replace(title.start(), title.end(), " ".repeat(title.end() - title.start()))
        );
        return masked.toString();
    }

    private List<Placed> titles() {
        List<Placed> linked = LINKED.matcher(this.body()).results()
            .map(link -> new Placed(link.start(1), link.end(1), link.start(), link.end())).toList();
        Stream<Placed> plain = TITLE.matcher(this.body()).results()
            .filter(span -> linked.stream().noneMatch(link -> link.covers(span.start())))
            .map(span -> new Placed(span.start(), span.end(), span.start(), span.end()));
        return Stream.concat(linked.stream(), plain).toList();
    }

    private boolean cited(Placed title) {
        return BEFORE.matcher(this.body().substring(0, title.outerStart())).find()
            && AFTER.matcher(this.body().substring(title.outerEnd())).find();
    }

    private record Placed(int start, int end, int outerStart, int outerEnd) {

        private boolean covers(int position) {
            return this.outerStart() <= position && position < this.outerEnd();
        }
    }
}
