package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a flat series of three or more items missing the final comma.
 *
 * <p>Without the final comma the last two items can be read as one compound item, and which reading
 * is meant depends on knowledge the reader may not have. The comma costs one character and settles
 * it.
 *
 * <p>Only a series whose items are single words is read. The ported linter cut a paragraph into
 * sentences with {@code _sentence_slices} and then looked for a series inside each slice, which let
 * it reach a series whose items carry their own commas and cost it the ability to say where the
 * defect was. Reading one series at a time and reporting it at the conjunction says exactly where
 * the comma is due, and a series of phrases is left alone rather than guessed at.
 */
record OxfordComma() implements BuiltInCheck {

    private static final Pattern SERIES = Pattern.compile(
        "\\b[\\w-]+(?:,\\s+[\\w-]+)+\\s+(and|or)\\s+[\\w-]+\\s*(?=[.!?]|$)",
        Pattern.CASE_INSENSITIVE
    );

    /*
     * The group the conjunction is matched in, which is where the missing comma belongs.
     */
    private static final int CONJUNCTION = 1;

    @Override
    public RuleId id() {
        return ProseReading.rule("OxfordComma");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new ProseReading(document).lines().stream().flatMap(OxfordComma::on).toList();
    }

    private static Stream<Finding> on(ProseLine line) {
        return SERIES.matcher(line.wording())
            .results()
            .map(
                match -> line.found(
                    match, CONJUNCTION, said(line.matched(match, CONJUNCTION))
                )
            );
    }

    private static String said(String conjunction) {
        return "Series before '%s' is missing the comma that separates its last two items"
            .formatted(conjunction);
    }
}
