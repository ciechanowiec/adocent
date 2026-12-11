package eu.ciechanowiec.adocent.rule.structure.reading;

import java.util.regex.Pattern;

/**
 * Letter runs counted by the heading and section length rules.
 *
 * <p>A word starts with a Unicode letter and keeps its following letters and combining marks.
 * Precomposed letters and letters carrying separate accents therefore give the same count without
 * rewriting the source. Digits and punctuation separate runs, and a lone accent starts no word.
 * Callers supply their own authored-wording view so that their markup exclusions remain intact.
 *
 * @param text the wording whose words are counted
 */
public record StructuralWords(String text) {

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}]*");

    /**
     * Counts the letter runs of the wording.
     *
     * @return how many words the wording holds
     */
    public long count() {
        return WORD.matcher(this.text()).results().count();
    }
}
