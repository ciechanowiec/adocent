package eu.ciechanowiec.adocent.convert.html;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A rendered HTML page in which every element marked with a language role declares that language.
 *
 * <p>Asciidoctor turns a role into a class and nothing more, so a passage marked {@code [.lang-en]}
 * on a Polish page reaches a browser as Polish text with an unusual class. The language a browser
 * and a screen reader go by is the {@code lang} attribute, which this page therefore receives beside
 * the class. The class stays, because style sheets and scripts may select by it.
 *
 * <p>Only the start tags of elements are read. Text that merely spells a tag, as a code listing
 * showing markup does, reaches the page with its angle brackets escaped and is never one of them. An
 * element that already declares a language keeps its own declaration.
 *
 * @param html the page as the converter wrote it
 */
public record LanguageAttributes(String html) {

    private static final String ROLE_PREFIX = "lang-";

    private static final Pattern START_TAG = Pattern.compile(
        "<([a-zA-Z][a-zA-Z0-9-]*+)((?:\\s++[^\\s\"'<>/=]++(?:\\s*+=\\s*+(?:\"[^\"]*+\"|'[^']*+'|[^\\s\"'<>=`]++))?+)*+)"
            + "(\\s*+/?>)"
    );

    private static final Pattern CLASS_ATTRIBUTE = Pattern.compile("(?:^|\\s)class\\s*+=\\s*+\"([^\"]*+)\"");

    private static final Pattern LANG_ATTRIBUTE = Pattern.compile("(?:^|\\s)lang\\s*+=");

    private static final Pattern LANGUAGE_ROLE = Pattern.compile(
        "(?:^|\\s)lang-([a-z]{2,3}+(?:-[A-Za-z0-9]{1,8}+)*+)(?=\\s|$)"
    );

    /**
     * Gives the page with the language of every marked element declared.
     *
     * @return the page, unchanged where no element carries a language role
     */
    public String declared() {
        if (!this.html().contains(ROLE_PREFIX)) {
            return this.html();
        }
        Matcher tag = START_TAG.matcher(this.html());
        StringBuilder page = new StringBuilder(this.html().length());
        while (tag.find()) {
            tag.appendReplacement(page, Matcher.quoteReplacement(declaredIn(tag)));
        }
        return tag.appendTail(page).toString();
    }

    private static String declaredIn(Matcher tag) {
        String attributes = tag.group(2);
        Matcher classes = CLASS_ATTRIBUTE.matcher(attributes);
        Matcher role = LANGUAGE_ROLE.matcher(classes.find() ? classes.group(1) : "");
        String declared = tag.group();
        if (role.find() && !LANG_ATTRIBUTE.matcher(attributes).find()) {
            declared = "<" + tag.group(1) + attributes + " lang=\"" + role.group(1) + "\"" + tag.group(3);
        }
        return declared;
    }
}
