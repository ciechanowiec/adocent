package eu.ciechanowiec.adocent.rule.markup.syntax;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupSyntaxMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
public record JsonSnippet(String text) {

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
    public Optional<SyntaxFault> fault(Language language) {
        try {
            return this.limited(language);
        } catch (JacksonException exception) {
            return Optional.of(at(exception.getLocation(), MarkupSyntaxMessage.JSON_INVALID, language));
        }
    }

    private Optional<SyntaxFault> limited(Language language) {
        try (JsonParser parser = FACTORY.createParser(ObjectReadContext.empty(), this.text())) {
            return roots(parser, language);
        } catch (StreamConstraintsException _) {
            return Optional.empty();
        }
    }

    private static Optional<SyntaxFault> roots(JsonParser parser, Language language) {
        if (Optional.ofNullable(parser.nextToken()).isEmpty()) {
            return Optional.of(
                new SyntaxFault(0, WordingCatalog.carried().text(MarkupSyntaxMessage.JSON_EMPTY, language))
            );
        }
        parser.skipChildren();
        return Optional.ofNullable(parser.nextToken())
            .map(_ -> at(parser.currentTokenLocation(), MarkupSyntaxMessage.JSON_SECOND, language));
    }

    private static SyntaxFault at(
        @Nullable TokenStreamLocation location, MarkupSyntaxMessage reason, Language language
    ) {
        int line = Math.max(FIRST, Optional.ofNullable(location).map(TokenStreamLocation::getLineNr).orElse(FIRST));
        int column = Math.max(
            FIRST, Optional.ofNullable(location).map(TokenStreamLocation::getColumnNr).orElse(FIRST)
        );
        WordingCatalog catalog = WordingCatalog.carried();
        return new SyntaxFault(
            line - FIRST,
            catalog.formatted(MarkupSyntaxMessage.JSON_POSITION, language, catalog.text(reason, language), line, column)
        );
    }
}
