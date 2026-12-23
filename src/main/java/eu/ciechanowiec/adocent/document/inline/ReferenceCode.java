package eu.ciechanowiec.adocent.document.inline;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Native monospaced delimiters inside one already bounded source context.
 *
 * @param written the context before literal examples are hidden
 */
public record ReferenceCode(String written) {

    private static final String ESCAPE = "\\";

    private static final Pattern UNCONSTRAINED = Pattern.compile("\\\\?``[^\\x00]+?``");

    private static final Pattern CONSTRAINED = Pattern.compile(
        "(\\\\|(?<![\\w;:\"'`}\\\\]))`[^\\s\\x00](?:[^\\x00]*?[^\\s\\x00])??`(?![\\w\"'`])",
        Pattern.UNICODE_CHARACTER_CLASS
    );

    /**
     * Applies native double delimiters before constrained single delimiters without crossing a protected gap.
     *
     * <p>Escaped candidates are consumed whole. The later constrained pass reads actual native
     * adjacency after double-candidate unescaping. Removed escape positions map matches back to source.
     *
     * @return text with demonstrated monospaced examples hidden at their original offsets
     */
    public String masked() {
        return this.written().contains("`") ? this.blanked() : this.written();
    }

    private String blanked() {
        StringBuilder masked = new StringBuilder(this.written());
        List<Integer> removed = new ArrayList<>();
        String nativeText = UNCONSTRAINED.matcher(this.written()).replaceAll(
            match -> {
                if (match.group().startsWith(ESCAPE)) {
                    removed.add(match.start());
                    return Matcher.quoteReplacement(match.group().substring(1));
                }
                String blank = " ".repeat(match.group().length());
                masked.replace(match.start(), match.end(), blank);
                return blank;
            }
        );
        CONSTRAINED.matcher(nativeText).results().filter(match -> !match.group().startsWith(ESCAPE)).forEach(
            match -> {
                int first = original(match.start(), removed);
                int last = original(match.end(), removed);
                masked.replace(first, last, " ".repeat(last - first));
            }
        );
        return masked.toString();
    }

    private static int original(int offset, List<Integer> removed) {
        int mapped = offset;
        for (int escape : removed) {
            if (escape <= mapped) {
                mapped++;
            }
        }
        return mapped;
    }
}
