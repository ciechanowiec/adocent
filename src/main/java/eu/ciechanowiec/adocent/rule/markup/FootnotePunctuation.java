package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Checks the final punctuation of citation and ordinary footnotes.
 *
 * <p>A citation ends with a period after its final source item. Ordinary text may instead end with
 * a question mark or an exclamation mark, followed by closing quotes or inline formatting. The
 * check recognizes those endings without deciding the sentence's grammatical form. Empty reuses
 * and unclosed macros remain outside the punctuation check.
 */
record FootnotePunctuation() implements BuiltInCheck {

    private static final String PERIOD = ".";

    private static final Pattern SENTENCE_END = Pattern.compile(
        "[.!?](?:[\"'\\u2019\\u201D\\u00BB)*_`+#^~\\]]|\\\\])*$"
    );

    @Override
    public RuleId id() {
        return MarkupReading.rule("FootnotePunctuation");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new MarkupReading(document).prose()
            .stream()
            .map(FootnoteMacro::outsideCode)
            .flatMap(List::stream)
            .map(FootnotePunctuation::finding)
            .flatMap(Optional::stream)
            .toList();
    }

    private static Optional<Finding> finding(FootnoteMacro macro) {
        return macro.body().end().stream()
            .mapToObj(end -> macro.line().text().substring(macro.end(), end))
            .filter(text -> !text.isEmpty())
            .flatMap(text -> violation(text).stream())
            .map(
                message -> new Finding(
                    macro.line().at(macro.column()),
                    message,
                    Optional.empty()
                )
            )
            .findFirst();
    }

    private static Optional<String> violation(String body) {
        boolean citation = CitedFootnote.citation(body);
        String text = body.stripTrailing();
        boolean finished = citation ? text.endsWith(PERIOD) : SENTENCE_END.matcher(text).find();
        if (finished) {
            return Optional.empty();
        }
        String message = citation
            ? "Citation footnote text must end with a period after its last source item"
            : "Ordinary footnote text must end with a period, question mark, or exclamation mark";
        return Optional.of(message);
    }
}
