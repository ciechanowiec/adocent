package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to a plural ending written in parentheses behind the word it inflects.
 */
record OptionalPlurals() implements BuiltInCheck {

    private static final Pattern PLURAL = Pattern.compile("\\b\\w+\\(s\\)");

    @Override
    public RuleId id() {
        return ConventionChecks.rule("OptionalPlurals");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Set<FunctionNotation> notation = FunctionNotation.of(parsed);
        DocumentSource masked = new AuthorWording(parsed).masked();
        return IntStream.rangeClosed(1, masked.count()).boxed()
            .flatMap(position -> on(masked, position, notation)).toList();
    }

    private static Stream<Finding> on(DocumentSource source, int position, Set<FunctionNotation> notation) {
        WordedLine line = new WordedLine(source.at(position));
        return PLURAL.matcher(line.wording()).results()
            .map(
                match -> line.found(
                    match, "'%s' writes the plural ending in parentheses".formatted(line.matched(match))
                )
            )
            .filter(finding -> !notation.contains(new FunctionNotation(position, finding.span())));
    }
}
