package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.config.AttributeEntry;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.config.RequiredHeader;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.message.StructureMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a document that does not open its body with the required HTML preamble.
 *
 * <p>The preamble carries the stylesheet the rendered document is read with, so it belongs at the
 * first block of the body, before any wording, and it belongs there once. A document that writes it
 * lower down, or twice, renders its opening pages unstyled, which is why a copy standing anywhere
 * else is a defect of its own rather than a second complaint about the same one.
 *
 * <p>The body begins after the configured document header, the language declaration that follows
 * it, and a blank line. No other project-owned declaration stands between them: a condition needed
 * only by the preamble belongs inside the preamble fragment instead. When the configured header is itself broken, the
 * rule falls back to
 * locating the body from the document's declarations and leaves the header defect to its own rule.
 *
 * @param configuration the effective configuration of the run, which carries the fragment
 */
record HtmlPreamble(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final String KEY = "htmlPreamble";

    private static final String COMMENT = "//";

    private static final int TITLE = 1;

    private static final Pattern ATTRIBUTE = Pattern.compile("^:!?[\\p{Alnum}_][^:]*:");

    private static final Pattern CONDITIONAL_ATTRIBUTE
        = Pattern.compile("^ifn?def::[^\\[]*\\[:[^\\[\\]]*]$");

    private static final Pattern BLOCK_ATTRIBUTES = Pattern.compile("^\\[.*]$");

    private static final int NO_TITLE = -1;

    @Override
    public RuleId id() {
        return StructureReading.rule("HTMLPreamble");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        List<String> fragment = new FragmentLines(this.configuration()).of(KEY);
        List<String> header = new FragmentLines(this.configuration()).of("header").stream()
            .filter(line -> !line.isBlank())
            .toList();
        List<StructureLine> lines = new StructureReading(parsed).lines();
        FragmentBlock block = new FragmentBlock(document.source(), fragment);
        int start = body(lines, header);
        if (fragment.isEmpty()) {
            return List.of();
        }
        RequiredFragment required = new RequiredFragment(block, KEY, document.language());
        return Stream.concat(
            unseparated(lines, block, start, document.language()).stream(),
            required.defects(start, opening(lines, block, start)).stream()
        ).toList();
    }

    /*
     * The leading blank line ends the AsciiDoc document header, and the trailing one keeps the next
     * source line out of the preamble. Without either, a preamble that textually starts at the
     * expected line can make a renderer read the following document as raw text.
     */
    private static Optional<Finding> unseparated(
        List<StructureLine> lines, FragmentBlock block, int start, Language language
    ) {
        return Optional.of(start)
            .filter(block.occurrences()::contains)
            .filter(
                at -> missingBlank(lines, at - 1)
                    || missingBlank(lines, at + block.lines().size())
            ).map(at -> separationFinding(lines.get(at).written(), language));
    }

    private static boolean missingBlank(List<StructureLine> lines, int at) {
        return at < 0 || at >= lines.size() || !lines.get(at).token().isEmpty();
    }

    private static Finding separationFinding(SourceLine line, Language language) {
        return Finding.at(line, WordingCatalog.carried().text(StructureMessage.PREAMBLE_SEPARATION, language));
    }

    private static SourceLine opening(List<StructureLine> lines, FragmentBlock block, int start) {
        return start >= 0 && start < lines.size() ? lines.get(start).written() : block.last();
    }

    private static int body(List<StructureLine> lines, List<String> header) {
        OptionalInt end = headerEnd(lines, header);
        return end.isPresent() ? afterHeader(lines, end.getAsInt()) : inferredBody(lines);
    }

    private static int afterHeader(List<StructureLine> lines, int end) {
        return IntStream.range(end + 1, lines.size())
            .filter(at -> !lines.get(at).token().isEmpty())
            .filter(at -> !lines.get(at).token().startsWith(COMMENT))
            .findFirst()
            .orElse(lines.size());
    }

    private static OptionalInt headerEnd(List<StructureLine> lines, List<String> header) {
        if (header.isEmpty()) {
            return OptionalInt.empty();
        }
        List<Integer> declarations = declarations(lines, header.size() + 1);
        List<Integer> fragment = declarations.subList(0, Math.min(header.size(), declarations.size()));
        return matches(lines, header, fragment)
            ? OptionalInt.of(ended(lines, header, declarations))
            : OptionalInt.empty();
    }

    private static int ended(List<StructureLine> lines, List<String> header, List<Integer> declarations) {
        int following = declarations.getLast();
        return declarations.size() > header.size() && language(lines.get(following))
            ? following
            : declarations.get(header.size() - 1);
    }

    /*
     * The language declaration that follows the fragment belongs to the header, whatever language it
     * names, so a wrong value is left to the header rule rather than read as the opening of the body.
     */
    private static boolean language(StructureLine line) {
        String attribute = new RequiredHeader().languageAttribute();
        return AttributeEntry.read(line.written().text()).filter(entry -> entry.name().equals(attribute)).isPresent();
    }

    private static List<Integer> declarations(List<StructureLine> lines, int limit) {
        return IntStream.range(title(lines) + 1, lines.size())
            .filter(at -> declaration(lines.get(at)))
            .limit(limit)
            .boxed()
            .toList();
    }

    private static boolean declaration(StructureLine line) {
        return !line.token().isEmpty() && !line.token().startsWith(COMMENT);
    }

    private static boolean matches(
        List<StructureLine> lines, List<String> header, List<Integer> declarations
    ) {
        return declarations.size() == header.size()
            && IntStream.range(0, header.size())
                .allMatch(at -> matches(lines, declarations.get(at), header.get(at)));
    }

    private static boolean matches(List<StructureLine> lines, int at, String expected) {
        return expected.equals(lines.get(at).written().text().stripTrailing());
    }

    private static int inferredBody(List<StructureLine> lines) {
        int title = title(lines);
        return IntStream.range(0, lines.size())
            .filter(at -> !above(lines.get(at), at <= title))
            .findFirst()
            .orElse(lines.size());
    }

    /*
     * A line stands above the body when it says nothing on its own account, when it is the title, or
     * when it is an attribute list styling that title. The header is read for what it holds rather
     * than for what it lacks, so each kind of line is named once.
     */
    private static boolean above(StructureLine line, boolean styling) {
        return preface(line.token())
            || styles(line.token(), styling)
            || line.heading().filter(level -> level == TITLE).isPresent();
    }

    /*
     * Only an attribute list written above the title styles that title, so the answer rests on where
     * the list stands as much as on what it says.
     */
    private static boolean styles(String token, boolean above) {
        return above && BLOCK_ATTRIBUTES.matcher(token).matches();
    }

    /*
     * A blank line, a comment, an attribute entry and a conditional declaring one all stand in the
     * document without saying anything the document reads as wording.
     */
    private static boolean preface(String token) {
        return token.isEmpty()
            || token.startsWith(COMMENT)
            || ATTRIBUTE.matcher(token).find()
            || CONDITIONAL_ATTRIBUTE.matcher(token).matches();
    }

    /*
     * An attribute list standing above the title styles the title rather than opening the body,
     * which a list standing below the header does. Where the title is written is what tells the two
     * apart, so a document with no title keeps every attribute list it writes in its body.
     */
    private static int title(List<StructureLine> lines) {
        return IntStream.range(0, lines.size())
            .filter(at -> lines.get(at).heading().filter(level -> level == TITLE).isPresent())
            .findFirst()
            .orElse(NO_TITLE);
    }
}
