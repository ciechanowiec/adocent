package eu.ciechanowiec.adocent.convert.tree;

import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Literal-protected payloads within an authored quotation block.
 *
 * <p>Native code and raw passthrough spans are consumed whole so their examples cannot be mistaken
 * for literal quotations. Unprotected block wording, attribution and active citations keep their
 * native interpretation. Only literal payloads containing a recognized statutory superscript change.
 *
 * @param text the block's source after citation preparation
 */
record ProtectedQuotations(String text) {

    private static final Pattern SPANS = Pattern.compile(
        "`+[^`]*`+|(?<![\\\\+])\\+\\+\\+.*?\\+\\+\\+"
            + "|(?<![\\\\+])\\+\\+(?!\\+)(?<double>.*?)\\+\\+(?!\\+)"
            + "|(?<![\\w;:\\\\])\\+(?<single>\\S(?:.*?\\S)?)\\+(?!\\w)"
            + "|(?<!\\\\)pass:(?:s|specialchars)\\[(?<macro>(?:\\\\.|[^]\\\\])*+)]"
            + "|pass:[a-z,-]*\\[(?:\\\\.|[^]\\\\])*+]",
        Pattern.DOTALL | Pattern.UNICODE_CHARACTER_CLASS
    );

    /**
     * Exposes legal superscripts without exposing any other content of a literal payload.
     *
     * @return the derived block source
     */
    String prepared() {
        return SPANS.matcher(this.text()).replaceAll(
            match -> Matcher.quoteReplacement(prepared(match))
        );
    }

    private static String prepared(MatchResult match) {
        Optional<String> payload = Optional.ofNullable(match.group("single"))
            .or(() -> Optional.ofNullable(match.group("double")))
            .or(() -> Optional.ofNullable(match.group("macro")).map(payloadText -> payloadText.replace("\\]", "]")));
        return payload.map(LiteralQuotation::new).filter(quote -> !quote.superscripts().isEmpty())
            .map(LiteralQuotation::prepared).orElseGet(match::group);
    }
}
