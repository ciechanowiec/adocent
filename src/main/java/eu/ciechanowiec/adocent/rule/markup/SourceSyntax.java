package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.BlockOrigin;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.NativeBlock;
import eu.ciechanowiec.adocent.facts.NativeContent;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Rejects a source block whose content does not parse in its declared language, for JSON and HTTP.
 *
 * <p>The check reads the native content of a native source block, never the displayed source text
 * re-parsed, and only while the parser substitutes nothing but special characters, so that the text
 * read is the text shown. A block substituting callouts, attributes or quotes shows something else
 * and is not assessed. JSON is read as one RFC 8259 JSON text. HTTP is read as RFC 9112 messages
 * under every line-ending reading the display leaves open. Parsing proves syntax and framing, not a
 * schema, a credential, an endpoint or a result.
 *
 * <p>A finding is placed at the faulty content line when every native content line equals the expanded
 * source line at the block's native position, which also holds across an include inside the block. Any
 * other block, such as one whose content a conditional or an indentation option changed, places the
 * finding at its first content line.
 */
record SourceSyntax() implements BuiltInCheck {

    private static final Set<String> SHOWN = Set.of("specialcharacters");

    private static final String SOURCE = "source";

    private static final Map<String, Function<String, Optional<SyntaxFault>>> PARSERS = Map.of(
        "json", text -> new JsonSnippet(text).fault(), "http", text -> new HttpStream(text).fault()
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
        return parsed.facts().blocks().stream().flatMap(read -> finding(source, read).stream()).toList();
    }

    private static Optional<Finding> finding(DocumentSource source, NativeBlock read) {
        Block block = read.block();
        Optional<BlockOrigin> origin = Optional.of(read.origin()).filter(
            assessed -> assessed.style().filter(SOURCE::equals).isPresent()
        );
        Optional<NativeContent> content = origin.flatMap(BlockOrigin::content)
            .filter(shown -> SHOWN.containsAll(shown.substitutions()));
        String language = block.languageTag().orElse("");
        return content.flatMap(shown -> fault(language, shown.text())).map(
            fault -> new Finding(
                place(source, block, origin.orElseThrow(), fault.line()),
                "Source block declared as %s %s".formatted(language, fault.reason()),
                Optional.empty()
            )
        );
    }

    private static Optional<SyntaxFault> fault(String language, String text) {
        return Optional.ofNullable(PARSERS.get(language)).flatMap(parser -> parser.apply(text));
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
