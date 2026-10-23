package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import eu.ciechanowiec.adocent.rule.structure.ListItemEnds;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects semicolons in authored prose, including headings, notes and source descriptions.
 *
 * <p>A semicolon hides the boundary between two statements inside one line, so a reader scanning for
 * sentences passes over one of them. Two sentences carry the same content and each can be quoted
 * on its own.
 *
 * <p>A semicolon that ends a list item, with nothing after it in the item but the word that joins the
 * last item, separates items rather than statements, and the item needs a comma or, as the last
 * one, a period. Where the fragment-list rule reports the item, it names that repair, so the
 * semicolon is left to it and the writer reads one finding. Any other item ending in a semicolon
 * gets the repair of a list item rather than the repair of a sentence.
 *
 * @param vocabulary the exact names whose punctuation the author must preserve
 */
record Semicolons(Vocabulary vocabulary) implements BuiltInCheck {

    private static final String SEMICOLON
        = ";";

    private static final Pattern PUNCTUATION = Pattern.compile(SEMICOLON);

    private static final Bilingual<Pattern> ITEM_END = new Bilingual<>(
        Pattern.compile("\\s*(?:(?:and|or)\\s*)?"), Pattern.compile("\\s*(?:(?:lub|oraz)\\s*)?")
    );

    private static final String MESSAGE = "Semicolon in authored prose; use separate sentences or a joining word";

    private static final String ITEM = "Semicolon at the end of a list item; end the list item with a comma";

    private static final String LAST_ITEM
        = "Semicolon at the end of a list item; end the final list item with a period";

    @Override
    public RuleId id() {
        return ProseReading.rule("Semicolons");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        AuthoredCharacters wording = new AuthoredCharacters(parsed);
        List<ListItemEnds.End> ends = new ListItemEnds(parsed, this.vocabulary()).all();
        Pattern itemEnd = ITEM_END.in(parsed);
        Stream<Finding> located = wording.source().lines().stream().map(WordedLine::new).flatMap(
            line -> PUNCTUATION.matcher(line.wording()).results().flatMap(
                match -> message(line, match, ends, itemEnd).map(message -> line.found(match, message)).stream()
            )
        );
        Stream<Finding> owned = wording.unlocated().stream().filter(
            field -> PUNCTUATION.matcher(wording.inline(field.value())).results()
                .anyMatch(match -> this.vocabulary().outsideName(field.value(), match.start(), match.end()))
        ).map(field -> Finding.at(field.line(), "Field '" + field.key() + "': " + MESSAGE));
        return Stream.concat(located, owned).distinct().toList();
    }

    private static Optional<String> message(
        WordedLine line, MatchResult match, List<ListItemEnds.End> ends, Pattern itemEnd
    ) {
        boolean closing = itemEnd.matcher(line.wording().substring(match.end())).matches();
        Optional<ListItemEnds.End> end = closing ? ending(line, ends) : Optional.empty();
        if (end.isEmpty()) {
            return Optional.of(MESSAGE);
        }
        return end.filter(item -> !item.reported()).map(item -> item.last() ? LAST_ITEM : ITEM);
    }

    private static Optional<ListItemEnds.End> ending(WordedLine line, List<ListItemEnds.End> ends) {
        return ends.stream().filter(
            candidate -> candidate.span().path().equals(line.masked().path())
                && candidate.span().endLine() == line.masked().number()
        ).findFirst();
    }
}
