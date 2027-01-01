package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Whether a word of legal wording opens a sentence as a reader sees it.
 *
 * <p>A word opens a sentence when only markup stands before it in its paragraph, item, cell or note,
 * or when a sentence ends before it. A reader never sees an inline anchor, the text of a footnote in
 * the place it is written, or the address of a link or a cross-reference, so none of them stands
 * before the word, and the first word of a link label opening a sentence is its opening word. Every
 * other masked character, such as code, still stands before it. A period ending an abbreviation of an
 * act ends no sentence.
 */
@UtilityClass
final class SentenceOpening {

    private static final Pattern HIDDEN = Pattern.compile(
        "footnote:[\\p{L}\\p{N}_-]*\\[(?:\\\\.|[^]\\\\])*+]"
            + "|(?<![\\p{L}\\p{N}])\\p{L}[\\p{L}\\p{N}+_-]*:[^\\s\\[]*\\["
            + "|<<[^,>]+,|\\[\\[[^]]*]]|\\[#[^]]*]"
    );

    private static final Pattern BEGINNING = Pattern.compile("(?U)[=*.\\s]*");

    private static final Pattern ENDED = Pattern.compile("(?Us).*[.!?]\\s*");

    /**
     * Says whether the wording at an offset opens a sentence.
     *
     * @param wording the legal wording
     * @param start   the offset of the word within the wording
     * @return whether nothing a reader sees stands between the word and the start of its sentence
     */
    static boolean at(LegalReferenceWording wording, int start) {
        String prefix = visible(wording, start);
        boolean ended = ENDED.matcher(prefix).matches() && !new ActAbbreviationCandidate(prefix).endsHere();
        return BEGINNING.matcher(prefix).matches() || ended;
    }

    private static String visible(LegalReferenceWording wording, int end) {
        String written = wording.source().raw().substring(wording.offset(), wording.offset() + end);
        StringBuilder shown = new StringBuilder(wording.text().substring(0, end));
        HIDDEN.matcher(written).results().toList().reversed()
            .forEach(hidden -> shown.delete(hidden.start(), hidden.end()));
        return shown.toString();
    }
}
