package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.BannedWording;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Checks which side of a closing quotation mark carries a comma or a period in the passage's language.
 *
 * <p>A question mark behind a closing quotation mark is left alone. The specification names the
 * comma and the period and nothing else, and a question mark outside a quotation is a question about
 * the quotation rather than a defect.
 * Polish checks retain abbreviation periods and leave complex quoted passages outside their scope.
 */
record QuotePunctuation() implements BuiltInCheck {

    private static final Pattern POLISH = Pattern.compile("\"[^\"\\r\\n.!?]*[\\p{L}\\p{N}][,.]\"");

    private static final Pattern ABBREVIATION = Pattern.compile(
        "(?iU)(?:\\b(?:itd|itp|godz|min|sek|r|str|nr|ust|art|np|tzw|prof|inż|hab|tj|tzn|zob|por)"
            + "|\\b(?-i:\\p{Lu}))\\.\"$"
    );

    private static final BannedWording SWEEP = new BannedWording(
        Pattern.compile("\"[^\"]+\"[.,]"),
        "'%s' leaves the comma or the period outside the quotation mark"
    );

    @Override
    public RuleId id() {
        return ConventionChecks.rule("QuotePunctuation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return parsed.document().language() == Language.POLISH
            ? new Wording(parsed).lines().stream().flatMap(QuotePunctuation::polish).toList()
            : SWEEP.found(parsed);
    }

    private static Stream<Finding> polish(WordedLine line) {
        return POLISH.matcher(line.wording()).results()
            .filter(match -> !ABBREVIATION.matcher(line.matched(match)).find())
            .map(match -> polishFinding(line, match));
    }

    private static Finding polishFinding(WordedLine line, MatchResult match) {
        return line.found(
            match, "'%s' places sentence punctuation inside the Polish quotation mark"
                .formatted(line.matched(match))
        );
    }
}
