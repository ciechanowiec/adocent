package eu.ciechanowiec.adocent.document.language;

import eu.ciechanowiec.adocent.document.wording.LanguageMarks;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The checking language of each complete native paragraph occurrence.
 *
 * <p>Only a block role covering the whole paragraph selects another checking language. Inline
 * spans and unsupported languages keep their existing narrow protections. Expanded positions
 * distinguish repeated includes and keep the language of the place that included the paragraph.
 *
 * @param parsed the original parse
 * @param blocks the block-language roles at expanded source positions
 */
public record ParagraphLanguages(ParsedDocument parsed, Map<Integer, String> blocks) {

    /**
     * Copies the language map so that the source ownership stays fixed.
     */
    public ParagraphLanguages {
        blocks = Map.copyOf(blocks);
    }

    /**
     * Reads block roles beside the native paragraph inventory.
     *
     * @param parsed the original parse
     */
    public ParagraphLanguages(ParsedDocument parsed) {
        this(parsed, new LanguageMarks(parsed.document().source()).blocks());
    }

    /**
     * Gives one wording reading per language, with the document's language first.
     *
     * @return the original reading when no paragraph needs routing, or language-specific projections
     */
    public List<ParsedDocument> readings() {
        if (this.routedLines().isEmpty()) {
            return List.of(this.parsed());
        }
        return Stream.concat(
            Stream.of(this.parsed().document().language()),
            this.paragraphs().stream().flatMap(paragraph -> this.marked(paragraph).stream())
        ).distinct()
            .map(language -> new LanguageReading(this, language).parsed())
            .toList();
    }

    /**
     * Gives the expanded lines whose block-language spelling belongs to a full checking pass.
     *
     * @return positions excluded from the legacy block-spelling check
     */
    public Set<Integer> routedLines() {
        return this.paragraphs().stream().filter(paragraph -> this.marked(paragraph).isPresent())
            .flatMap(paragraph -> positions(paragraph).boxed())
            .collect(Collectors.toUnmodifiableSet());
    }

    List<BodyParagraph> paragraphs() {
        return this.parsed().document().body().paragraphs().stream()
            .map(
                paragraph -> new BodyParagraph(
                    paragraph, paragraph.location().position(), paragraph.location().lineCount(),
                    paragraph.location().lastColumn()
                )
            ).toList();
    }

    List<BodyParagraph> in(Language language) {
        return this.paragraphs().stream()
            .filter(paragraph -> this.marked(paragraph).orElse(this.parsed().document().language()) == language)
            .toList();
    }

    Optional<Language> marked(BodyParagraph paragraph) {
        Optional<String> first = Optional.ofNullable(this.blocks().get(paragraph.position()));
        return first.filter(
            code -> positions(paragraph).allMatch(position -> code.equals(this.blocks().get(position)))
        ).flatMap(
            code -> Stream.of(Language.values()).filter(language -> language.label().equals(code)).findFirst()
        );
    }

    private static IntStream positions(BodyParagraph paragraph) {
        return IntStream.range(paragraph.position(), paragraph.position() + paragraph.lineCount());
    }
}
