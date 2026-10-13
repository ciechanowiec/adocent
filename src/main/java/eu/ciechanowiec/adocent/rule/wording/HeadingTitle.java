package eu.ciechanowiec.adocent.rule.wording;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The title whose capitalization a heading declares, after an optional item label.
 *
 * <p>The label and its optional status symbol identify the item rather than opening its title.
 * Both readings lose the same prefix, so code and names retain their positions within the title.
 * Findings still belong to the original heading, which keeps their source columns unchanged.
 * Paragraph headers keep their own sentence boundary.
 *
 * @param written the title with its original inline markup
 * @param wording the same title with non-author wording masked
 */
public record HeadingTitle(String written, String wording) {

    private static final String IDENTIFIER = "(?=[\\p{L}\\p{Nd}_-]*\\p{Nd})\\p{L}[\\p{L}\\p{Nd}_-]*";

    private static final Pattern PREFIX = Pattern.compile(
        "^\\h*(?:[\\p{S}\\p{M}\\x{200D}]+\\h+)?(?:"
            + IDENTIFIER + "|`" + IDENTIFIER + "`|``" + IDENTIFIER + "``):\\h+"
    );

    /**
     * Reads the title boundary once for both the written and masked heading content.
     *
     * @param heading the native heading whose case is being checked
     * @return the title, or the complete heading content when no label opens it
     */
    public static HeadingTitle of(WordedHeading heading) {
        String written = heading.written().text().substring(heading.column() - 1);
        Matcher prefix = PREFIX.matcher(written);
        int start = prefix.find() ? prefix.end() : 0;
        return new HeadingTitle(written.substring(start), heading.wording().substring(start));
    }
}
