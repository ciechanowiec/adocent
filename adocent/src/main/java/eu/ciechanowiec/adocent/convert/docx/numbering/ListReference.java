package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The list one paragraph of a converted DOCX belongs to.
 *
 * <p>A paragraph of a list carries no marker and no column of its own. It names a numbering and a
 * level within it, and everything about how it looks is read from there.
 *
 * @param level  the level within the numbering the paragraph belongs to
 * @param number the numbering the paragraph belongs to
 */
record ListReference(int level, String number) {

    private static final Pattern NUMBERING = Pattern.compile("<w:numPr>(.*?)</w:numPr>", Pattern.DOTALL);

    private static final Pattern LEVEL = Pattern.compile("<w:ilvl w:val=\"(\\d+)\"");

    private static final Pattern NUMBER = Pattern.compile("<w:numId w:val=\"(\\d+)\"");

    /**
     * Reads which list one paragraph belongs to.
     *
     * @param paragraph the paragraph to read
     * @return the list it belongs to, or nothing where it belongs to none
     */
    static Optional<ListReference> in(String paragraph) {
        Matcher numbering = NUMBERING.matcher(ParagraphProperties.in(paragraph).orElse(""));
        if (!numbering.find()) {
            return Optional.empty();
        }
        Matcher level = LEVEL.matcher(numbering.group(1));
        Matcher number = NUMBER.matcher(numbering.group(1));
        return level.find() && number.find()
            ? Optional.of(new ListReference(Integer.parseInt(level.group(1)), number.group(1)))
            : Optional.empty();
    }
}
