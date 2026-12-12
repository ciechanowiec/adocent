package eu.ciechanowiec.adocent.convert.tree;

import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Literal evidence with only catalog-recognized statutory superscripts exposed to native rendering.
 *
 * <p>The text around each superscript uses escaped passthrough content, rather than paired plus
 * delimiters that a quoted plus could close. Brackets are character references before the native
 * parser sees them, so neither a quoted macro nor a closing bracket can end the surrounding footnote.
 * The original evidence is never changed.
 *
 * @param text the original quotation payload
 */
record LiteralQuotation(String text) {

    private static final Pattern SUPERSCRIPT = Pattern.compile("\\^[^\\^]+\\^");

    /**
     * Gives complete superscript spans inside valid catalogued unit designations.
     *
     * @return the spans at their original offsets
     */
    List<MatchResult> superscripts() {
        return new LegalReferenceGrammar(this.text()).units().stream().filter(LegalUnitSpan::validDesignations)
            .flatMap(
                unit -> SUPERSCRIPT.matcher(this.text()).region(unit.match().start(), unit.match().end()).results()
            ).toList();
    }

    /**
     * Prepares the quotation for every native export backend.
     *
     * @return literal text pieces surrounding native superscript notation
     */
    String prepared() {
        StringBuilder prepared = new StringBuilder();
        int start = 0;
        for (MatchResult superscript : this.superscripts()) {
            prepared.append(literal(this.text().substring(start, superscript.start()))).append(superscript.group());
            start = superscript.end();
        }
        return prepared.append(literal(this.text().substring(start))).toString();
    }

    private static String literal(String text) {
        String escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("[", "&#91;").replace("]", "&#93;");
        return text.isEmpty() ? "" : "pass:[" + escaped + "]";
    }
}
