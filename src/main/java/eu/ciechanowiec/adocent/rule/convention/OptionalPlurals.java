package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to a plural ending written in parentheses behind the word it inflects.
 *
 * <p>An English document writes the ending as {@code (s)}. A Polish plural has several endings, and
 * a letter in parentheses also marks an open grammatical gender, as in {@code Pan(i)}, or an index,
 * as in {@code max(i)}. A Polish ending is therefore objected to only when the dictionary reads the
 * word before it as a singular noun and the word with the ending as the plural of the same noun.
 */
record OptionalPlurals() implements BuiltInCheck {

    private static final Pattern ENGLISH = Pattern.compile("\\b\\w+\\(s\\)");

    private static final Pattern POLISH = Pattern.compile(
        "(?<![\\p{L}\\p{N}_])(\\p{L}{2,})\\((i|y|e|ów)\\)(?![\\p{L}\\p{N}_])"
    );

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final int STEM = 1;

    private static final int ENDING = 2;

    @Override
    public RuleId id() {
        return ConventionChecks.rule("OptionalPlurals");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Set<FunctionNotation> notation = FunctionNotation.of(parsed);
        DocumentSource masked = new AuthorWording(parsed).masked();
        Language language = parsed.document().language();
        return IntStream.rangeClosed(1, masked.count()).boxed()
            .flatMap(position -> on(masked, position, notation, language)).toList();
    }

    private static Stream<Finding> on(
        DocumentSource source, int position, Set<FunctionNotation> notation, Language language
    ) {
        WordedLine line = new WordedLine(source.at(position));
        boolean polish = language == Language.POLISH;
        return (polish ? POLISH : ENGLISH).matcher(line.wording()).results()
            .filter(match -> !polish || plural(match))
            .map(
                match -> line.found(
                    match, "'%s' writes the plural ending in parentheses".formatted(line.matched(match))
                )
            )
            .filter(finding -> !notation.contains(new FunctionNotation(position, finding.span())));
    }

    private static boolean plural(MatchResult match) {
        String stem = match.group(STEM);
        String inflected = stem + match.group(ENDING);
        return READINGS.of(stem).stream()
            .filter(reading -> WordReadings.tagged(reading, "subst:sg"))
            .anyMatch(reading -> READINGS.reads(inflected, "subst:pl", WordReadings.lemma(reading)));
    }
}
