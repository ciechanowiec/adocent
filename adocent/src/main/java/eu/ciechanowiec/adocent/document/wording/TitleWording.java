package eu.ciechanowiec.adocent.document.wording;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Exact italicized mentions of titles declared by this document's sources.
 *
 * @param titles the title values already supplied by recognized source records
 */
record TitleWording(Set<String> titles) {

    /**
     * Copies the declared title values.
     */
    TitleWording {
        titles = Set.copyOf(titles);
    }

    /**
     * Preserves positions while protecting only a complete, case-sensitive title mention.
     *
     * @param written the original inline wording
     * @param wording the same-position view with independently evidenced quotations protected
     * @return the wording with exact title occurrences blanked
     */
    String masked(String written, String wording) {
        StringBuilder masked = new StringBuilder(wording);
        for (
            String title : this.titles().stream().filter(written::contains).sorted(
                (first, second) -> Integer.compare(second.length(), first.length())
            ).toList()
        ) {
            String exact = Pattern.quote(title);
            Pattern.compile(
                "(?<![\\p{L}\\p{N}_\\\\])_" + exact + "_(?![\\p{L}\\p{N}_])"
                    + "|(?<![_\\\\])__" + exact + "__(?!_)"
            ).matcher(written).results().forEach(
                match -> masked.replace(match.start(), match.end(), match.group().replaceAll("[^\\n]", " "))
            );
        }
        return masked.toString();
    }
}
