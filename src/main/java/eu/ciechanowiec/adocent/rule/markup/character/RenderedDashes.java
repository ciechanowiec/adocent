package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Authored double hyphens that normal Asciidoctor replacements render as em dashes.
 *
 * <p>Spaces, line boundaries and word characters follow the renderer's two replacement patterns.
 * Tabs, escapes, longer hyphen runs and command flags do not match those patterns. Matching the
 * original text before checking the protected view prevents masked syntax from inventing spaces.
 *
 * @param vocabulary the exact declared names whose characters are preserved
 */
record RenderedDashes(Vocabulary vocabulary) {

    private static final String WORD = "[\\p{L}\\p{M}\\p{N}\\p{Pc}]";

    private static final Pattern DASH = Pattern.compile(
        "(?<![^ \\n])--(?=[ \\n]|$)|(?<=" + WORD + ")--(?=" + WORD + ")"
    );

    /**
     * Finds the renderer's dash notation in the same authored contexts as literal dash characters.
     *
     * @param parsed the document with its original source positions
     * @return one finding per double hyphen outside protected wording
     */
    List<Finding> found(ParsedDocument parsed) {
        Language language = parsed.document().language();
        String message = WordingCatalog.carried().text(MarkupCharacterMessage.DOUBLE_HYPHEN, language);
        return new AuthoredLines(parsed).findings(
            (line, authored) -> this.on(line, authored, message),
            (field, wording) -> this.owned(field, wording, message, language)
        );
    }

    private Stream<Finding> on(SourceLine line, String authored, String message) {
        return this.matches(line.text(), authored).map(
            match -> new Finding(
                new SourceSpan(line.path(), line.number(), match.start() + 1, line.number(), match.end()),
                message, Optional.of(match.start() > 0 && line.text().charAt(match.start() - 1) != ' ' ? " - " : "-")
            )
        );
    }

    private Stream<Finding> owned(SourceField field, AuthoredCharacters wording, String message, Language language) {
        return this.matches(field.value(), wording.inline(field.value())).limit(1)
            .map(
                _ -> Finding.at(
                    field.line(), WordingCatalog.carried().formatted(
                        CommonMessage.FIELD, language, field.key(), message
                    )
                )
            );
    }

    private Stream<MatchResult> matches(String original, String authored) {
        return DASH.matcher(original).results()
            .filter(match -> authored.substring(match.start(), match.end()).equals(match.group()))
            .filter(match -> this.vocabulary().outsideName(original, match.start(), match.end()));
    }
}
