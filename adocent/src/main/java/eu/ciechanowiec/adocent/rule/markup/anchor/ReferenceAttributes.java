package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.MarkupAnchorMessage;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reference labels declared through block attributes instead of bibliography anchors.
 *
 * <p>Quoted attribute values are masked before reading names, so a role or title containing the
 * word reftext is not mistaken for a declaration. An ID attribute form already receives the
 * canonical-anchor diagnostic and does not receive another finding here.
 *
 * @param lines the document's source lines, with their markup context
 */
record ReferenceAttributes(List<MarkupLine> lines) {

    private static final Pattern ATTRIBUTE = Pattern.compile("^\\s*\\[(?!\\[)[^]\\n]*]\\s*$");

    private static final Pattern QUOTED = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*+\"|'(?:\\\\.|[^'\\\\])*+'");

    private static final Pattern LABEL = Pattern.compile("(?<=[\\[,])\\s*reftext\\s*=");

    /**
     * Copies the lines whose reference attributes are inspected.
     */
    ReferenceAttributes {
        lines = List.copyOf(lines);
    }

    @Override
    public List<MarkupLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Reports reference attributes that bypass the bibliography-only label notation.
     *
     * @return findings at the attribute declarations
     */
    List<Finding> findings(Language language) {
        String message = WordingCatalog.carried().text(MarkupAnchorMessage.REFTEXT, language);
        return this.lines().stream()
            .filter(MarkupLine::prose)
            .filter(line -> ATTRIBUTE.matcher(line.markupMasked()).matches())
            .filter(line -> MarkupAnchors.on(line).findAny().isEmpty())
            .flatMap(
                line -> LABEL.matcher(
                    QUOTED.matcher(line.markupMasked())
                        .replaceAll(match -> " ".repeat(match.group().length()))
                ).results()
                    .map(
                        match -> new Finding(
                            line.at(match.start() + 1),
                            message,
                            Optional.empty()
                        )
                    )
            ).toList();
    }
}
