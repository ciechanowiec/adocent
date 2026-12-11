package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Rejects a document that declares a rendering attribute the configuration file owns.
 *
 * <p>A conversion sets the theme and the font directories itself, from what the configuration file
 * names, and an attribute set that way outranks the same attribute declared in the document. A
 * document declaring one is therefore read by nobody: it names a theme or a directory the conversion
 * goes on to ignore, and it tells a reader that the document settles something the configuration
 * file settles.
 *
 * <p>A declaration shown inside a listing, a literal block or a block comment is an illustration of
 * one rather than a declaration the document makes, so the lines of such a block are passed over the
 * way the required document fragments pass over them.
 */
record ConfiguredAttribute() implements BuiltInCheck {

    /*
     * The attributes a conversion sets for itself. The directory of themes is among them because it
     * exists to resolve the theme, which is named as a whole path and resolved against nothing.
     */
    private static final Set<String> OWNED = Set.of("pdf-theme", "pdf-themesdir", "pdf-fontsdir");

    private static final Pattern DECLARATION = Pattern.compile("^:!?([A-Za-z\\d_][A-Za-z\\d_-]*)!?:(?:\\s|$)");

    @Override
    public RuleId id() {
        return StructureReading.rule("ConfiguredAttribute");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        StructureReading reading = new StructureReading(parsed);
        List<StructureLine> lines = reading.lines();
        Collection<Integer> quoted = new FragmentBlock(parsed.document().source(), List.of()).quoted();
        return IntStream.range(0, lines.size())
            .filter(at -> !quoted.contains(at))
            .mapToObj(lines::get)
            .flatMap(line -> owned(line, parsed.document().language()).stream())
            .toList();
    }

    private static List<Finding> owned(StructureLine line, Language language) {
        Matcher declared = DECLARATION.matcher(line.written().text().strip());
        return declared.find() && OWNED.contains(declared.group(1))
            ? List.of(reported(line, declared.group(1), language))
            : List.of();
    }

    private static Finding reported(StructureLine line, String attribute, Language language) {
        return Finding.at(
            line.written(), WordingCatalog.carried().formatted(
                StructureMessage.CONFIGURED_ATTRIBUTE, language, attribute
            )
        );
    }
}
