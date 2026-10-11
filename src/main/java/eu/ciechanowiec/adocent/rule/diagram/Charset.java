package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.document.DrawingCharacters;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Requires ASCII drawings except for precomposed Polish letters in recognized Polish-language labels.
 *
 * <p>The first unsupported character is reported without proposing a lossy character replacement.
 */
record Charset() implements BuiltInCheck {

    private static final int ASCII_LIMIT = 128;

    private static final String ENGLISH_MESSAGE
        = "Use ASCII characters in an English diagram; mark a Polish diagram block with lang-pl";

    private static final String POLISH_MESSAGE
        = "Use ASCII drawing characters; only recognized labels may also contain precomposed Polish letters";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("Charset");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().flatMap(Charset::nonAscii).toList();
    }

    private static Stream<Finding> nonAscii(DiagramBlock block) {
        boolean polish = block.language() == Language.POLISH;
        String message = polish ? POLISH_MESSAGE : ENGLISH_MESSAGE;
        DrawingCharacters characters = new DrawingCharacters(
            block.lines().stream().map(line -> line.written().text()).toList()
        );
        return IntStream.range(0, block.lines().size()).boxed().flatMap(
            row -> IntStream.range(0, block.lines().get(row).count())
                .filter(column -> block.lines().get(row).at(column) >= ASCII_LIMIT)
                .filter(column -> !polish || !characters.polishLabel(row, column))
                .mapToObj(column -> block.lines().get(row).found(column, message))
        ).limit(1);
    }
}
