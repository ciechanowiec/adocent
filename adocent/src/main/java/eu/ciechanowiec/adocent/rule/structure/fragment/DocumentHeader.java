package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.config.AttributeEntry;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RequiredHeader;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a document that does not open its declarations with the required document header.
 *
 * <p>The required declarations stand together directly under the document title, in the order the
 * configuration writes them, and a document may declare more of its own below them. A blank line and
 * an ordinary comment interrupt nothing, so neither is counted as a declaration. A document that
 * writes none of the fragment, or that runs out of declarations before the fragment ends, is missing
 * the fragment, and that is reported at the title, where the fragment was due. A document that
 * writes the fragment but differs inside it is reported at the first declaration it differs on.
 *
 * <p>The fragment is shared by the documents of every language, so the language declaration is not
 * part of it: the declaration after the fragment states the document language. Once the header is
 * complete, nothing later may set or unset an attribute it declares, because a later declaration
 * would silently replace the required value.
 *
 * @param configuration the effective configuration of the run, which carries the fragment
 */
record DocumentHeader(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final String KEY = "header";

    private static final String COMMENT = "//";

    private static final int TITLE = 1;

    @Override
    public RuleId id() {
        return StructureReading.rule("DocumentHeader");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        List<String> fragment = new FragmentLines(this.configuration()).of(KEY).stream()
            .filter(line -> !line.isBlank())
            .toList();
        StructureReading reading = new StructureReading(parsed);
        return fragment.isEmpty()
            ? List.of()
            : raised(reading, fragment, new FragmentBlock(document.source(), fragment).quoted(), document.language());
    }

    private static List<Finding> raised(
        StructureReading reading, List<String> fragment, Collection<Integer> quoted, Language language
    ) {
        List<StructureLine> lines = reading.lines();
        return reading.headings().stream()
            .filter(heading -> heading.level() == TITLE)
            .findFirst()
            .map(title -> reported(title, declarations(lines, title.index(), quoted), fragment, language))
            .orElseGet(() -> List.of(missing(lines.getFirst().written(), language)));
    }

    private static List<Finding> reported(
        Heading title, List<StructureLine> declared, List<String> fragment, Language language
    ) {
        return differing(declared, fragment)
            .map(
                at -> at < declared.size()
                    ? changed(declared.get(at).written(), fragment.get(at), language)
                    : missing(title.line().written(), language)
            ).map(List::of)
            .orElseGet(() -> completed(title, declared, fragment, language));
    }

    private static Optional<Integer> differing(List<StructureLine> declared, List<String> fragment) {
        return IntStream.range(0, fragment.size())
            .filter(
                at -> at >= declared.size()
                    || !fragment.get(at).equals(declared.get(at).written().text().stripTrailing())
            ).boxed()
            .findFirst();
    }

    /*
     * The declaration after the fragment is where the language belongs. A language declaration
     * written there with a wrong value is reported as that declaration, and every later line is read
     * for declarations that change the header. A line written there that declares no language at all
     * is still read for such a change, because it can be both.
     */
    private static List<Finding> completed(
        Heading title, List<StructureLine> declared, List<String> fragment, Language language
    ) {
        String attribute = new RequiredHeader().languageAttribute();
        String required = ":%s: %s".formatted(attribute, language.label());
        int next = fragment.size();
        Optional<StructureLine> following = Optional.of(next).filter(at -> at < declared.size()).map(declared::get);
        Optional<AttributeEntry> written = following.flatMap(DocumentHeader::entry)
            .filter(entry -> entry.name().equals(attribute));
        boolean stated = written.filter(entry -> !entry.unset() && entry.value().equals(language.label())).isPresent();
        Optional<Finding> undeclared = stated
            ? Optional.empty()
            : Optional.of(
                languageFinding(
                    following.map(StructureLine::written).orElse(title.line().written()), required, language
                )
            );
        Set<String> governed = Stream.concat(
            fragment.stream().flatMap(line -> AttributeEntry.read(line).stream()).map(AttributeEntry::name),
            Stream.of(attribute)
        ).collect(Collectors.toSet());
        int after = written.isPresent() ? next + 1 : next;
        return Stream.concat(
            undeclared.stream(),
            declared.stream().skip(after).flatMap(line -> redeclared(line, governed, language).stream())
        ).toList();
    }

    private static Optional<AttributeEntry> entry(StructureLine line) {
        return AttributeEntry.read(line.written().text());
    }

    private static Optional<Finding> redeclared(StructureLine line, Set<String> governed, Language language) {
        return entry(line)
            .map(AttributeEntry::name)
            .filter(governed::contains)
            .map(
                name -> Finding.at(
                    line.written(),
                    WordingCatalog.carried().formatted(StructureMessage.HEADER_REDECLARED, language, name)
                )
            );
    }

    /*
     * A declaration a document shows inside a listing or a literal block is an example on display
     * rather than a declaration the document makes, so a quoted line never counts as one of the
     * first declarations after the title, nor as a later declaration that changes the header.
     */
    private static List<StructureLine> declarations(
        List<StructureLine> lines, int title, Collection<Integer> quoted
    ) {
        return IntStream.range(title + 1, lines.size())
            .filter(at -> !quoted.contains(at))
            .mapToObj(lines::get)
            .filter(line -> !line.token().isEmpty())
            .filter(line -> !line.token().startsWith(COMMENT))
            .toList();
    }

    private static Finding missing(DocumentElement title, Language language) {
        return Finding.at(title, WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_MISSING, language, KEY));
    }

    private static Finding changed(DocumentElement written, String required, Language language) {
        return Finding.at(
            written, WordingCatalog.carried().formatted(StructureMessage.FRAGMENT_CHANGED, language, KEY, required)
        );
    }

    private static Finding languageFinding(DocumentElement written, String required, Language language) {
        return Finding.at(
            written, WordingCatalog.carried().formatted(StructureMessage.HEADER_LANGUAGE, language, required)
        );
    }
}
