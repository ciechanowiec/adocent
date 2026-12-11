package eu.ciechanowiec.adocent.rule.markup.block;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.rule.DocumentCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a verbatim block whose every line is indented.
 *
 * <p>A verbatim block is already inset by the stylesheet, so spaces baked into every line of the
 * content inset it a second time and the content sits visibly off-center inside its own frame. The
 * inset belongs to the theme, and the content starts at the first column. Indentation that only
 * some lines carry is the shape of the content and is left alone.
 */
record VerbatimFlushLeft() implements DocumentCheck {

    private static final int FIRST = 1;

    @Override
    public RuleId id() {
        return MarkupReading.rule("VerbatimFlushLeft");
    }

    @Override
    public List<Finding> findings(Document document) {
        return document.body().blocks().stream()
            .flatMap(block -> on(block, document.language()))
            .toList();
    }

    private static Stream<Finding> on(Block block, Language language) {
        return block.lines().stream().filter(line -> !line.isBlank())
            .mapToInt(VerbatimFlushLeft::leading).min()
            .stream()
            .filter(indent -> indent >= FIRST)
            .mapToObj(
                indent -> new Finding(
                    opening(block),
                    WordingCatalog.carried().formatted(MarkupBlockMessage.INDENTED_VERBATIM, language, indent),
                    Optional.empty()
                )
            );
    }

    private static int leading(String line) {
        return line.length() - line.stripLeading().length();
    }

    private static SourceSpan opening(Block block) {
        SourceSpan span = block.span();
        int offset = IntStream.range(0, block.lines().size()).filter(index -> !block.lines().get(index).isBlank())
            .findFirst().orElse(0);
        int line = Math.min(span.startLine() + offset, span.endLine());
        return new SourceSpan(span.path(), line, FIRST, line, FIRST);
    }
}
