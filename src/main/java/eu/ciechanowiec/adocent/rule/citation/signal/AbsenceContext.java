package eu.ciechanowiec.adocent.rule.citation.signal;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Immediate exceptions and comparison idioms that don't establish complete absence.
 *
 * <p>The lexicon has already recognized the word and its language. Here, the rest of its phrase
 * distinguishes ordinary absence from forms such as {@code nothing but steel} and
 * {@code nic poza stalą}. Normalizing this local view preserves the original diagnostic offsets.
 * Other quantifiers retain their own checks. This boundary doesn't infer what a statement negates.
 *
 * @param text the original claim or quotation containing the recognized word
 */
record AbsenceContext(String text) {

    private static final String NONE = "scope:none";

    private static final Pattern ENGLISH = Pattern.compile(
        "(?iuU)(?:nothing\\s+(?:but|else|other|less\\s+than|short\\s+of|if\\s+not)"
            + "|none\\s+(?:but|other|too|the))\\b"
    );

    private static final Pattern POLISH = Pattern.compile(
        "(?iuU)(?:nic(?:zego|zemu|zym)?\\s+(?:(?:więcej\\s+)?(?:poza|oprócz|prócz)|"
            + "inn(?:ego|emu|ym)|więcej|tylko)|żad\\p{L}*\\s+inn(?:y|a|e|ą|ego|ej|emu|ym|i|ych|ymi))\\b"
    );

    boolean keeps(SignalMatch signal) {
        return !NONE.equals(signal.name()) || !this.qualified(signal.offset());
    }

    private boolean qualified(int offset) {
        String phrase = Normalizer.normalize(this.text().substring(offset), Normalizer.Form.NFC);
        return ENGLISH.matcher(phrase).lookingAt() || POLISH.matcher(phrase).lookingAt();
    }
}
