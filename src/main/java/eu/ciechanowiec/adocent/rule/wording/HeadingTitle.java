package eu.ciechanowiec.adocent.rule.wording;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The title whose capitalization a heading declares, after an optional item label or typed number.
 *
 * <p>The label and its optional status symbol identify the item rather than opening its title. So
 * does a typed {@link HeadingLabel}, such as {@code 2.1.} in {@code 2.1. Uwierzytelnianie tokenem},
 * {@code a)} or {@code IV.}, whose first word is the word after the label. A single number without
 * label punctuation, as in {@code 5 kroków}, and an ordinal before a lowercase word, as in
 * {@code 18. urodziny}, remain part of the title. A paragraph sign before a number, with or without a
 * period, as in {@code § 1. Postanowienia ogólne}, numbers a section of a contract or terms of service,
 * so the word after it opens the title as well.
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
        "^\\h*(?:(?:[\\p{S}\\p{M}\\x{200D}]+\\h+)?(?:"
            + IDENTIFIER + "|`" + IDENTIFIER + "`|``" + IDENTIFIER + "``):\\h+)"
    );

    private static final Pattern SECTION = Pattern.compile(
        "^\\h*[*_]{0,2}§\\h*[1-9]\\p{Nd}{0,2}\\.?[*_]{0,2}\\h+(?=\\S)"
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
        String wording = heading.wording();
        Matcher section = SECTION.matcher(wording);
        int label = section.find() ? section.end() : HeadingLabel.of(wording).map(HeadingLabel::end).orElse(0);
        int start = prefix.find() ? prefix.end() : label;
        return new HeadingTitle(written.substring(start), wording.substring(start));
    }
}
