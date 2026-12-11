package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A Polish ordinal number written in digits without its period.
 *
 * <p>Polish writes an ordinal number in digits with a period, as in {@code do ukończenia 18. roku
 * życia} or {@code w 14. dniu}. The rule reads a number directly before a noun form that only an
 * ordinal can govern: a singular locative such as {@code dniu}, {@code tygodniu} or {@code miesiącu},
 * and {@code roku życia}, for which a cardinal number takes {@code lat}. The noun {@code roku} alone
 * also follows a year, as in {@code w 2020 roku}, which takes no period, so it is read only with
 * {@code życia}. A decimal number and a number joined to a word are not read.
 */
record OrdinalPeriod() implements BuiltInCheck {

    private static final Pattern ORDINAL = Pattern.compile(
        "(?iu)(?<![\\p{L}\\p{N}])(?<![0-9][.,])[0-9]+"
            + "(?=(?<noun>\\s+(?:roku\\s+życia|dniu|tygodniu|miesiącu))(?![\\p{L}\\p{N}]))"
    );

    private static final Pattern SPACES = Pattern.compile("\\s+");

    @Override
    public RuleId id() {
        return PolishChecks.rule("OrdinalPeriod");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return new Wording(parsed).lines().stream().flatMap(line -> on(line, language)).toList();
    }

    private static Stream<Finding> on(WordedLine line, Language language) {
        return ORDINAL.matcher(line.wording()).results().map(match -> found(line, match, language));
    }

    private static Finding found(WordedLine line, MatchResult match, Language language) {
        String number = match.group();
        String noun = SPACES.matcher(match.group("noun")).replaceAll(" ");
        Finding finding = line.found(
            match, WordingCatalog.carried().formatted(
                PolishMessage.ORDINAL_PERIOD, language, number, noun, number, noun
            )
        );
        return new Finding(finding.span(), finding.message(), Optional.of(number + "."));
    }
}
