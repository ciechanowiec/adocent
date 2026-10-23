package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.WordingCase;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Objects to a Polish filler phrase that carries no content.
 *
 * <p>Every entry of the corpus is a phrase a sentence reads the same way without. A reader who meets
 * one has to read it before finding out that it said nothing, so the sentence costs more and says no
 * more than the sentence with the phrase struck out.
 *
 * <p>{@code W sumie} also means "in total", and it carries that sense before an amount, as in
 * {@code w sumie około 120 osób}. A number written in digits within the next two words is that
 * amount, so the phrase is not a filler there.
 */
record BadWords() implements BuiltInCheck {

    private static final String TOTAL = "w sumie";

    private static final Pattern AMOUNT = Pattern.compile("\\s+(?:\\S+\\s+)?\\d.*");

    private static final BannedWording SWEEP = BannedWording.of(
        "polish/bad-words",
        WordingCase.ANY_SCRIPT,
        "'%s' is a filler phrase, and the sentence says the same with it struck out"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("BadWords");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource source = parsed.document().source();
        return SWEEP.found(parsed).stream().filter(finding -> !total(finding.span(), source)).toList();
    }

    private static boolean total(SourceSpan span, DocumentSource source) {
        String text = source.at(span.startLine()).text();
        boolean located = span.startLine() == span.endLine() && span.endColumn() <= text.length();
        return located && TOTAL.equals(
            text.substring(span.startColumn() - 1, span.endColumn()).toLowerCase(Locale.ROOT)
        )
            && AMOUNT.matcher(text.substring(span.endColumn())).matches();
    }
}
