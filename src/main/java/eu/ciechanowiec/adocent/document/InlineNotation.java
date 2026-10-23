package eu.ciechanowiec.adocent.document;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Inline syntax protected at its original positions before authored wording is checked.
 *
 * @param text            the wording after citation and quotation protection
 * @param inlineLanguages whether inline language wrappers expose their protected content
 * @param quotations      whether the text carries quotations {@link QuotationWording} opened
 */
record InlineNotation(String text, boolean inlineLanguages, boolean quotations) {

    private static final Pattern CODE = Pattern.compile("`+[^`]+`+");

    private static final List<Pattern> INLINE = List.of(
        LanguageMarks.SPAN,
        Pattern.compile("\\b\\p{Alpha}[\\p{Alnum}+_-]*:[^\\s\\[]*\\[[^]]*]"),
        Pattern.compile("\\b(?:https?|ftp)://\\S+"),
        Pattern.compile("\\bmailto:\\S+"),
        Pattern.compile("<<[^>]*>>"),
        Pattern.compile("&(?:#[0-9]+|#x[0-9A-Fa-f]+|[A-Za-z][A-Za-z0-9]+);"),
        Pattern.compile("\\[\\[[^]]*]]"),
        Pattern.compile("\\+\\+?\\+?[^+\\s][^+]*\\+\\+?\\+?"),
        Pattern.compile("\\{[\\p{Alnum}_][\\p{Alnum}_-]*}")
    );

    /**
     * Protects inline notation in wording whose quotations stay blanked with it.
     *
     * @param text            the wording after citation and quotation protection
     * @param inlineLanguages whether inline language wrappers expose their protected content
     */
    InlineNotation(String text, boolean inlineLanguages) {
        this(text, inlineLanguages, false);
    }

    /*
     * Code owns its complete delimiters before a URL or macro inside it can consume the closing
     * backticks. Reading those damaged delimiters later would pair them with the next code span,
     * hiding the prose between the spans and exposing the literals they were meant to protect.
     */
    String masked() {
        String hidden = new ReferenceNaming(blanked(this.text(), CODE)).blanked();
        for (Pattern pattern : this.protectedSyntax()) {
            hidden = blanked(hidden, pattern);
        }
        String shown = this.quotations() ? QuotationWording.closed(hidden) : hidden;
        return this.inlineLanguages() ? LanguageMarks.unmarkedInline(shown) : shown;
    }

    private List<Pattern> protectedSyntax() {
        return this.inlineLanguages()
            ? INLINE.stream().filter(pattern -> !LanguageMarks.SPAN.equals(pattern)).toList()
            : INLINE;
    }

    private static String blanked(String text, Pattern pattern) {
        StringBuilder built = new StringBuilder(text);
        pattern.matcher(text).results().forEach(match -> replace(built, match));
        return built.toString();
    }

    private static void replace(StringBuilder built, MatchResult match) {
        built.replace(match.start(), match.end(), blank(built.substring(match.start(), match.end())));
    }

    private static String blank(CharSequence text) {
        return text.toString().replaceAll("[^\\n]", " ");
    }
}
