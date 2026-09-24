package eu.ciechanowiec.adocent.rule.markup;

import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.ObjectReadContext;
import tools.jackson.core.TokenStreamLocation;
import tools.jackson.core.exc.StreamConstraintsException;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonReadFeature;

/**
 * The content of one block read as exactly one RFC 8259 JSON text.
 *
 * <p>Every lenient read feature is off, so comments, single quotes, trailing commas, non-numeric
 * numbers and leading zeros fail as the grammar says they do. The grammar allows repeated member
 * names, and the streaming parser leaves them alone. A second value after the first one is rejected
 * explicitly, because the streaming parser would otherwise read it as the next root. Content beyond
 * the parser's nesting or number-length constraints is not assessed rather than called invalid.
 *
 * @param text the native block content
 */
record JsonSnippet(String text) {

    private static final JsonFactory FACTORY = JsonFactory.builder()
        .disable(JsonReadFeature.ALLOW_JAVA_COMMENTS, JsonReadFeature.values())
        .build();

    private static final int FIRST = 1;

    /**
     * Parses the content.
     *
     * @return the fault that stops the content from being one JSON text, empty when it is one or when the
     *         parser's resource constraints leave it unassessed
     */
    Optional<SyntaxFault> fault() {
        try {
            return this.limited();
        } catch (JacksonException exception) {
            return Optional.of(at(exception.getLocation(), "is not valid JSON"));
        }
    }

    private Optional<SyntaxFault> limited() {
        try (JsonParser parser = FACTORY.createParser(ObjectReadContext.empty(), this.text())) {
            return roots(parser);
        } catch (StreamConstraintsException _) {
            return Optional.empty();
        }
    }

    private static Optional<SyntaxFault> roots(JsonParser parser) {
        if (Optional.ofNullable(parser.nextToken()).isEmpty()) {
            return Optional.of(new SyntaxFault(0, "holds no JSON value"));
        }
        parser.skipChildren();
        return Optional.ofNullable(parser.nextToken())
            .map(_ -> at(parser.currentTokenLocation(), "holds a second JSON value after the first one"));
    }

    private static SyntaxFault at(@Nullable TokenStreamLocation location, String reason) {
        int line = Math.max(FIRST, Optional.ofNullable(location).map(TokenStreamLocation::getLineNr).orElse(FIRST));
        int column = Math.max(
            FIRST, Optional.ofNullable(location).map(TokenStreamLocation::getColumnNr).orElse(FIRST)
        );
        return new SyntaxFault(line - FIRST, "%s at content line %d, column %d".formatted(reason, line, column));
    }
}
