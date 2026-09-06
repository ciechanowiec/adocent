package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The document read as only the wording its author wrote for a reader.
 *
 * <p>A rule about wording is about what a reader reads, and a document carries a great deal that no
 * reader ever reads as wording: comments, attribute entries, URLs, macros, monospaced spans,
 * verbatim blocks, and the bibliography entries and citation locators that state where a claim came
 * from. Each of those is blanked out here, once, so that no rule has to work out again which of them
 * it was meant to skip. A cross-reference and a link
 * are the one exception a reader makes: the words
 * they show are read, and only the naming behind those words is blanked.
 *
 * <p>Blanking replaces every excluded character with a space rather than removing it, so the masked
 * sources are line for line and column for column the sources they were masked from. A rule may
 * therefore look for wording in the masked view and report what it finds at the place the view gives,
 * and the place is the place the wording really was written at.
 *
 * @param source the expanded sources to read the wording of
 */
public record AuthorWording(DocumentSource source) {

    private static final List<Pattern> WHOLE_LINE = List.of(
        Pattern.compile("^//"),
        Pattern.compile("^:!?[\\p{Alnum}_][^:]*:"),
        Pattern.compile("^\\[.*]\\s*$")
    );

    private static final List<Pattern> INLINE = List.of(
        FootnoteMarkup.pattern(),
        Pattern.compile("\\b\\p{Alpha}[\\p{Alnum}+_-]*:[^\\s\\[]*\\[[^]]*]"),
        Pattern.compile("\\b(?:https?|ftp)://\\S+"),
        Pattern.compile("\\bmailto:\\S+"),
        Pattern.compile("<<[^>]*>>"),
        Pattern.compile("\\[\\[[^]]*]]"),
        Pattern.compile("`+[^`]+`+"),
        Pattern.compile("\\+\\+?\\+?[^+\\s][^+]*\\+\\+?\\+?"),
        Pattern.compile("\\{[\\p{Alnum}_][\\p{Alnum}_-]*}")
    );

    /*
     * The two views of a document, read once for the lifetime of the process. Reading them costs a
     * pass over every line with every pattern, and finding the bibliography inside that pass costs a
     * pass of its own, while more than a hundred rules read the same document through them. The
     * sources are a value, so a document read twice is remembered under the same key, and a lint run
     * holds one document.
     */
    private static final Map<DocumentSource, Views> VIEWED = new ConcurrentHashMap<>();

    /**
     * Gives the sources with everything that is not author-written wording blanked out.
     *
     * @return the masked sources, line for line and column for column the sources they mask
     */
    public DocumentSource masked() {
        return this.views().masked();
    }

    /**
     * Gives the one-based numbers of the lines that carry no author-written wording at all.
     *
     * <p>These are the lines masking blanks out whole rather than in part: a verbatim block and its
     * delimiters, a comment, an attribute entry, a block attribute list, and a bibliography entry. A
     * structure rule reads markup a wording rule leaves out, so it reads the lines themselves rather
     * than the masked text, and asks here which of them the document does not write as wording.
     *
     * @return the numbers of the lines that hold no author-written wording
     */
    public Set<Integer> excluded() {
        return this.views().excluded();
    }

    /**
     * Gives the masked sources as one text, with the line breaks they were written with kept.
     *
     * @return the text of the masked sources
     */
    public String text() {
        return this.masked().text();
    }

    private Views views() {
        return VIEWED.computeIfAbsent(this.source(), AuthorWording::viewsOf);
    }

    private static Views viewsOf(DocumentSource source) {
        Set<Integer> silent = excludedIn(source);
        DocumentSource masked = new DocumentSource(
            IntStream.rangeClosed(1, source.count())
                .mapToObj(number -> line(source.at(number), silent.contains(number)))
                .toList()
        );
        return new Views(masked, silent);
    }

    private static Set<Integer> excludedIn(DocumentSource source) {
        Set<Integer> silent = silencedIn(source);
        return IntStream.rangeClosed(1, source.count())
            .filter(number -> silent.contains(number) || whole(source.at(number).text()))
            .boxed()
            .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean whole(CharSequence text) {
        return WHOLE_LINE.stream().anyMatch(pattern -> pattern.matcher(text).find());
    }

    private static Set<Integer> silencedIn(DocumentSource source) {
        Collection<Integer> silent = new LinkedHashSet<>(new VerbatimRegions(source).lines());
        silent.addAll(new Bibliography(source, List.of()).lines());
        return Set.copyOf(silent);
    }

    private static SourceLine line(SourceLine written, boolean whole) {
        return new SourceLine(written.path(), written.number(), blankedOut(written.text(), whole));
    }

    private static String blankedOut(String text, boolean whole) {
        if (whole) {
            return blank(text);
        }
        String hidden = new ReferenceNaming(text).blanked();
        for (Pattern pattern : INLINE) {
            hidden = blanked(hidden, pattern);
        }
        return hidden;
    }

    private static String blanked(String text, Pattern pattern) {
        StringBuilder built = new StringBuilder(text);
        pattern.matcher(text).results().forEach(match -> replace(built, match));
        return built.toString();
    }

    private static void replace(StringBuilder built, MatchResult match) {
        built.replace(match.start(), match.end(), blank(built.substring(match.start(), match.end())));
    }

    private static String blank(CharSequence text) {
        return " ".repeat(text.length());
    }

    private record Views(DocumentSource masked, Set<Integer> excluded) {
    }
}
