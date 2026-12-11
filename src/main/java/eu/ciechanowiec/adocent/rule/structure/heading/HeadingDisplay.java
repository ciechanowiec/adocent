package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.document.inline.CharacterReferences;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Native rendered heading words, preserving case-sensitive code identifiers.
 *
 * @param rendered the inline title rendering retained by the existing parse
 */
record HeadingDisplay(String rendered) {

    private static final Pattern TAG = Pattern.compile("<[^>]*>");

    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Zs}]+");

    private static final Pattern CODE = Pattern.compile("(?U)<code\\b[^>]*>(.*?)</code>");

    /**
     * Gives the visible words without presentation markup.
     *
     * @return normalized visible heading text
     */
    String visible() {
        return visible(this.rendered());
    }

    private static String visible(String rendered) {
        String text = new CharacterReferences(TAG.matcher(rendered).replaceAll("")).resolved();
        return SPACE.matcher(text).replaceAll(" ").strip();
    }

    /**
     * Compares wording while retaining distinct case-sensitive identifiers written as code in both headings.
     *
     * @param other the earlier heading
     * @return whether ordinary wording supplies no distinguishing words
     */
    boolean sameWording(HeadingDisplay other) {
        return this.visible().equalsIgnoreCase(other.visible()) && !this.differentCode(other);
    }

    private boolean differentCode(HeadingDisplay other) {
        return this.code().stream().anyMatch(
            own -> other.code().stream()
                .anyMatch(
                    earlier -> own.offset() == earlier.offset() && own.text().equalsIgnoreCase(earlier.text())
                        && !own.text().equals(earlier.text())
                )
        );
    }

    private List<CodeWord> code() {
        return CODE.matcher(this.rendered()).results().map(
            match -> new CodeWord(
                visible(this.rendered().substring(0, match.start()) + "x").length() - 1,
                visible(match.group(1))
            )
        ).toList();
    }

    private record CodeWord(int offset, String text) {
    }
}
