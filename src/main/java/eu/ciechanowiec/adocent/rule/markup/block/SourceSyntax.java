package eu.ciechanowiec.adocent.rule.markup.block;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.parse.BlockOrigin;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.facts.parse.NativeContent;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.rule.markup.syntax.HttpStream;
import eu.ciechanowiec.adocent.rule.markup.syntax.JsonSnippet;
import eu.ciechanowiec.adocent.rule.markup.syntax.SyntaxFault;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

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
 * <p>A finding is placed as {@link ContentPlacement} places it.
 */
record SourceSyntax() implements BuiltInCheck {

    private static final Set<String> SHOWN = Set.of("specialcharacters", "highlight");

    private static final String SOURCE = "source";

    private static final Map<String, BiFunction<String, Language, Optional<SyntaxFault>>> PARSERS = Map.of(
        "json", (text, language) -> new JsonSnippet(text).fault(language),
        "http", (text, language) -> new HttpStream(text).fault(language)
    );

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
                new ContentPlacement(source, block, origin.orElseThrow()).at(fault.line()),
                WordingCatalog.carried().formatted(MarkupBlockMessage.SYNTAX_FAULT, language, declared, fault.reason()),
                Optional.empty()
            )
        );
    }

    private static Optional<SyntaxFault> fault(String declared, String text, Language language) {
        return Optional.ofNullable(PARSERS.get(declared)).flatMap(parser -> parser.apply(text, language));
    }
}
