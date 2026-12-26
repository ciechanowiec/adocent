package eu.ciechanowiec.adocent.rule.markup.footnote;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.code.CodeSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Rejects a monospaced address joined to the macro that follows it.
 *
 * <p>A monospaced address still becomes a link, and Asciidoctor ends the target of such a link only
 * at a space or a bracket. The delimiter closing the span does not stop it, and by the time the macro
 * substitution runs the span has already become a tag. The target therefore runs through the closing
 * delimiter and into the following macro, whose brackets it swallows as the text of one link: the
 * macro is dropped and its body is spilled into the sentence. The conversion succeeds and says
 * nothing. A space before the macro, or a passthrough span, ends the target where it should end.
 */
record AutolinkBoundary() implements BuiltInCheck {

    private static final Pattern ADDRESS = Pattern.compile("^(?:https?|file|ftp|irc)://[^\\s\\[\\]]*$");

    private static final Pattern SWALLOWED = Pattern.compile("[^\\s\\[\\]]*\\[");

    @Override
    public RuleId id() {
        return MarkupReading.rule("AutolinkBoundary");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(
            MarkupCodeMessage.JOINED_ADDRESS, parsed.document().language()
        );
        return new MarkupReading(parsed).prose()
            .stream()
            .map(CodeSpan::in)
            .flatMap(List::stream)
            .filter(CodeSpan::interpreted)
            .filter(span -> ADDRESS.matcher(span.inner()).matches())
            .filter(span -> SWALLOWED.matcher(span.tail()).lookingAt())
            .map(span -> new Finding(span.line().at(span.following()), message, Optional.empty()))
            .toList();
    }
}
