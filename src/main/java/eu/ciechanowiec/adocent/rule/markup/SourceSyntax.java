package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.BlockOrigin;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.NativeBlock;
import eu.ciechanowiec.adocent.facts.NativeContent;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.IntStream;

/**
 * Rejects a source block whose content does not parse in its declared language, for JSON and HTTP.
 *
 * <p>The check reads the native content of a native source block, never the displayed source text
 * re-parsed, and only while the parser substitutes nothing but special characters, so that the text
 * read is the text shown. A syntax highlighter that escapes the text itself, such as Rouge, takes the
 * place of that substitution under the name {@code highlight} and shows the same text, so it is read
 * the same way. A block substituting callouts, attributes or quotes shows something else and is not
 * assessed. JSON is read as one RFC 8259 JSON text. HTTP is read as RFC 9112 messages
 * under every line-ending reading the display leaves open. Parsing proves syntax and framing, not a
 * schema, a credential, an endpoint or a result.
 *
 * <p>A finding is placed at the faulty content line when every native content line equals the expanded
 * source line at the block's native position, which also holds across an include inside the block. Any
 * other block, such as one whose content a conditional or an indentation option changed, places the
 * finding at its first content line.
 */
record SourceSyntax() implements BuiltInCheck {

    private static final Set<String> SHOWN = Set.of("specialcharacters", "highlight");

    private static final String SOURCE = "source";

    private static final Map<String, BiFunction<String, Language, Optional<SyntaxFault>>> PARSERS = Map.of(
        "json", (text, language) -> new JsonSnippet(text).fault(language),
        "http", (text, language) -> new HttpStream(text).fault(language)
    );

    private static final String FEED = "\n";

    private static final int FIRST = 1;

    @Override
    public RuleId id() {
        return MarkupReading.rule("SourceSyntax");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource source = parsed.document().source();
        Language language = parsed.document().language();
        return parsed.facts().blocks().stream().flatMap(read -> finding(source, read, language).stream()).toList();
    }

    private static Optional<Finding> finding(DocumentSource source, NativeBlock read, Language language) {
        Block block = read.block();
        Optional<BlockOrigin> origin = Optional.of(read.origin()).filter(
            assessed -> assessed.style().filter(SOURCE::equals).isPresent()
        );
        Optional<NativeContent> content = origin.flatMap(BlockOrigin::content)
            .filter(shown -> SHOWN.containsAll(shown.substitutions()));
        String declared = block.languageTag().orElse("");
        return content.flatMap(shown -> fault(declared, shown.text(), language)).map(
            fault -> new Finding(
                place(source, block, origin.orElseThrow(), fault.line()),
                WordingCatalog.carried().formatted(MarkupBlockMessage.SYNTAX_FAULT, language, declared, fault.reason()),
                Optional.empty()
            )
        );
    }

    private static Optional<SyntaxFault> fault(String declared, String text, Language language) {
        return Optional.ofNullable(PARSERS.get(declared)).flatMap(parser -> parser.apply(text, language));
    }

    private static SourceSpan place(DocumentSource source, Block block, BlockOrigin origin, int line) {
        int position = origin.position();
        List<String> lines = origin.content().map(read -> List.of(read.text().split(FEED, -1))).orElse(List.of());
        boolean aligned = position + lines.size() - FIRST <= source.count() && IntStream.range(0, lines.size())
            .allMatch(index -> source.at(position + index).text().equals(lines.get(index)));
        SourceSpan span = block.span();
        return aligned ? source.spanIn(position + line, FIRST, FIRST)
            : new SourceSpan(span.path(), span.startLine(), FIRST, span.startLine(), FIRST);
    }
}
