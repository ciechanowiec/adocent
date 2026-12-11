package eu.ciechanowiec.adocent.document.prose;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The filling in of attribute references in a piece of source text.
 *
 * <p>The specification has the document parsed after the attributes have been filled in, so the
 * wording a rule reads is the wording a reader meets rather than the reference that stands for it. A
 * reference the document never defines is left as it was written, which is what Asciidoctor itself
 * does and what keeps an undefined reference visible to the rule that objects to it.
 *
 * @param attributes the attributes the document defines
 */
public record AttributeText(Map<String, String> attributes) {

    private static final Pattern REFERENCE = Pattern.compile("\\{([a-zA-Z0-9_][a-zA-Z0-9_-]*)}");

    public AttributeText {
        attributes = Map.copyOf(attributes);
    }

    @Override
    public Map<String, String> attributes() {
        return Map.copyOf(this.attributes);
    }

    /**
     * Fills in every reference the document defines, and folds line breaks into single spaces.
     *
     * @param raw the source text to fill in
     * @return the filled-in wording, as one line
     */
    public String filled(CharSequence raw) {
        Map<String, String> defined = this.attributes();
        Matcher references = REFERENCE.matcher(raw);
        StringBuilder filled = new StringBuilder();
        while (references.find()) {
            references.appendReplacement(
                filled,
                Matcher.quoteReplacement(defined.getOrDefault(references.group(1), references.group()))
            );
        }
        references.appendTail(filled);
        return filled.toString().replace('\n', ' ').strip();
    }
}
