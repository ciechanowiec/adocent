package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a comma written as a character reference.
 *
 * <p>A comma coded as a numeric character reference renders as the comma it stands for, and Asciidoctor renders a
 * typed comma just as well in the text of a link or a cross-reference. The code only hides the comma
 * from every check that reads the wording: a missing space after it, or a comma before a word that
 * takes none, goes unreported. A reference coding another character is left alone, because some of
 * them escape characters AsciiDoc reads as markup.
 */
record CodedComma() implements BuiltInCheck {

    private static final Pattern CODED = Pattern.compile("&#(?:0*44|[xX]0*2[cC]);");

    @Override
    public RuleId id() {
        return MarkupReading.rule("CodedComma");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new MarkupReading(parsed).prose().stream().flatMap(CodedComma::on).toList();
    }

    private static Stream<Finding> on(MarkupLine line) {
        return CODED.matcher(line.markupMasked()).results().map(
            coded -> new Finding(
                line.span(coded.start() + 1, coded.end()),
                "Comma written as the character reference '" + coded.group()
                    + "', which hides it from the checks; type the comma",
                Optional.of(",")
            )
        );
    }
}
