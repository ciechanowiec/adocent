package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a paragraph or list item opening with an adversative conjunction.
 *
 * <p>A paragraph that opens by announcing a contrast has spent its first word on the shape of the
 * argument rather than on the argument. The contrast is visible from the two claims themselves.
 *
 * <p>The opening of a paragraph is read from the parse rather than from the first word of a line.
 * The ported linter cut its author units out of the source with {@code _author_units} and then
 * tested each line of them, which reached a sentence that merely happened to start a line inside a
 * paragraph. The specification names the paragraph and the list item, so the check reads where the
 * parse says the wording of each begins.
 */
record ParagraphBut() implements BuiltInCheck {

    private static final Pattern ADVERSATIVE
        = Pattern.compile("^\\s*But\\b", Pattern.CASE_INSENSITIVE);

    @Override
    public RuleId id() {
        return ProseReading.rule("ParagraphBut");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new ProseReading(document).units().stream().flatMap(ParagraphBut::on).toList();
    }

    private static Stream<Finding> on(ProseUnit unit) {
        return ADVERSATIVE.matcher(unit.wording())
            .results()
            .map(match -> unit.found(match, said(match.group().strip())));
    }

    private static String said(String opener) {
        return "Paragraph opens with '%s', which announces a turn the sentences already make"
            .formatted(opener);
    }
}
