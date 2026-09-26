package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects semicolons in authored prose, including headings, notes and source descriptions.
 *
 * <p>A semicolon hides the boundary between two statements inside one line, so a reader scanning for
 * sentences passes over one of them. Two sentences carry the same content and each can be quoted
 * on its own.
 *
 * @param vocabulary the exact names whose punctuation the author must preserve
 */
record Semicolons(Vocabulary vocabulary) implements BuiltInCheck {

    private static final String SEMICOLON
        = ";";

    private static final Pattern PUNCTUATION = Pattern.compile(SEMICOLON);

    private static final String MESSAGE = "Semicolon in authored prose; use separate sentences or a joining word";

    @Override
    public RuleId id() {
        return ProseReading.rule("Semicolons");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        AuthoredCharacters wording = new AuthoredCharacters(parsed);
        Stream<Finding> located = wording.source().lines().stream().map(WordedLine::new)
            .flatMap(line -> PUNCTUATION.matcher(line.wording()).results().map(match -> line.found(match, MESSAGE)));
        Stream<Finding> owned = wording.unlocated().stream().filter(
            field -> PUNCTUATION.matcher(wording.inline(field.value())).results()
                .anyMatch(match -> this.vocabulary().outsideName(field.value(), match.start(), match.end()))
        )
            .map(field -> Finding.at(field.line(), "Field '" + field.key() + "': " + MESSAGE));
        return Stream.concat(located, owned).distinct().toList();
    }
}
