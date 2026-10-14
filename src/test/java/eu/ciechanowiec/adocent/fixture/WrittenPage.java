package eu.ciechanowiec.adocent.fixture;

import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

/**
 * One page of markup carrying the wording of the generated sources.
 *
 * <p>The page is written with everything the reading of a page has to drop or resolve: a script and
 * a style block, whose content no reader ever saw, a comment, and character references written by
 * name, by decimal number and by hexadecimal number. The script says something the page does not,
 * so a fixture quoting it would find nothing, which is what proves the block was dropped rather
 * than merely stripped of its tags.
 */
@UtilityClass
final class WrittenPage {

    /**
     * Writes a page of markup carrying the wording of the generated sources.
     *
     * @return the page, as text
     */
    static String markup() {
        return ("<!DOCTYPE html><html><head><style>body { color: #000 }</style>"
            + "<script>var hidden = \"The retention period is 900 calendar days.\";</script>"
            + "</head><body><!-- the page as it was archived -->%s"
            + "<p>Signed &amp; filed &#8212; &#x2014; &nbsp;by the registrar.</p>"
            + "</body></html>").formatted(wrapped());
    }

    private static String wrapped() {
        return ArchivedText.LINES.stream()
            .map("<p>%s</p>"::formatted)
            .collect(Collectors.joining());
    }
}
