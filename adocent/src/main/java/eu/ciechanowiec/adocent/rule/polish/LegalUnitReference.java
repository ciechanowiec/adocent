package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.inline.CrossReferences;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.message.PolishReferenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.notation.RejectedUnitPhrase;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingLabel;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Author-written Polish statutory references following the shared catalog grammar.
 *
 * <p>Wording protection preserves quotations, code, source metadata and exact titles. Recognition
 * keeps malformed identifiers intact, so a repair changes their notation rather than their value.
 */
record LegalUnitReference() implements BuiltInCheck {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    private static final Pattern SPACES = Pattern.compile("(?U)\\s+");

    private static final Pattern LABEL_PREFIX = Pattern.compile("(?U)[=#.\\s\\x{0}]*");

    private static final Pattern BLOCK_TITLE = Pattern.compile("(?U)\\.(?=[^\\s.])");

    private static final Pattern LABEL_SUFFIX = Pattern.compile("(?U)\\.?[\\s\\x{0}]*");

    @Override
    public RuleId id() {
        return PolishChecks.rule("LegalUnitReference");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Set<HeadingLine> headings = parsed.document().sections().stream()
            .map(section -> new HeadingLine(section.span().path(), section.span().startLine()))
            .collect(Collectors.toUnmodifiableSet());
        Language language = parsed.document().language();
        return LegalReferenceWording.in(parsed).stream().filter(wording -> !ownLabel(wording, headings))
            .flatMap(wording -> on(wording, cited(wording, headings), language)).distinct().toList();
    }

    /*
     * A heading that opens with a typed paragraph or article number, as in "== § 1 Informacje poufne" or
     * "== Art. 27. Odstąpienie od umowy", numbers its section rather than citing a provision.
     * Structure.HeadingNumber reports that label, so the unit is left out here, while the rest of the
     * heading remains checked.
     */
    private static List<LegalUnitSpan> cited(LegalReferenceWording wording, Set<HeadingLine> headings) {
        List<LegalUnitSpan> units = new LegalReferenceGrammar(wording.text()).units();
        SourceSpan line = wording.span(0, 0);
        boolean heading = headings.contains(new HeadingLine(line.path(), line.startLine()));
        boolean typed = heading && !units.isEmpty() && typedLabel(wording.text(), units.getFirst());
        return typed ? units.subList(1, units.size()) : units;
    }

    private static boolean typedLabel(String text, LegalUnitSpan unit) {
        int start = unit.match().start();
        return LABEL_PREFIX.matcher(text.substring(0, start)).matches()
            && HeadingLabel.of(text.substring(start)).filter(label -> label.offset() == 0)
                .filter(HeadingLabel::provision).isPresent();
    }

    /*
     * A heading or block title made of nothing but one statutory unit, such as "== Art. 27." or
     * ".Artykuł 12", labels the provision below it rather than citing one. A heading or title with any
     * other wording remains checked.
     */
    private static boolean ownLabel(LegalReferenceWording wording, Set<HeadingLine> headings) {
        SourceSpan line = wording.span(0, 0);
        boolean label = headings.contains(new HeadingLine(line.path(), line.startLine()))
            || BLOCK_TITLE.matcher(wording.text()).lookingAt();
        List<LegalUnitSpan> units = new LegalReferenceGrammar(wording.text()).units();
        return label && units.size() == 1 && bare(wording.text(), units.getFirst());
    }

    private static boolean bare(String text, LegalUnitSpan unit) {
        return LABEL_PREFIX.matcher(text.substring(0, unit.match().start())).matches()
            && LABEL_SUFFIX.matcher(text.substring(unit.match().end())).matches();
    }

    private static Finding found(
        LegalReferenceWording source, MatchResult match, String message, Optional<String> replacement
    ) {
        return new Finding(source.span(match.start(), match.end()), message, replacement);
    }

    private static Stream<Finding> on(LegalReferenceWording line, List<LegalUnitSpan> units, Language language) {
        Stream<Finding> spelling = units.stream().flatMap(unit -> spelling(line, unit, language).stream());
        Stream<Finding> phrases = units.stream().flatMap(unit -> phrases(line, unit, language));
        Stream<Finding> order = IntStream.range(1, units.size())
            .mapToObj(at -> order(line, units.subList(0, at), units.get(at), language)).flatMap(Optional::stream);
        Stream<Finding> periods = IntStream.range(1, units.size())
            .mapToObj(at -> period(line, units.get(at - 1), units.get(at), language)).flatMap(Optional::stream);
        List<LegalUnitSpan> cited = units.stream().filter(unit -> !linked(line, unit)).toList();
        return Stream.of(spelling, phrases, order, periods, new ReferencedAct(line, cited, language).missing())
            .flatMap(findings -> findings);
    }

    /*
     * A reference to the document's own provision is an xref, as in "xref:#par-5[§ 5]". Its label names
     * no act, while its notation remains checked.
     */
    private static boolean linked(LegalReferenceWording line, LegalUnitSpan unit) {
        String written = line.source().raw().substring(line.offset(), line.offset() + line.text().length());
        return new CrossReferences(written).all().stream().filter(CrossReference::local)
            .anyMatch(reference -> reference.start() <= unit.match().start() && unit.match().end() <= reference.end());
    }

    private static Optional<Finding> spelling(LegalReferenceWording line, LegalUnitSpan unit, Language language) {
        MatchResult match = unit.match();
        if (!unit.validDesignations()) {
            return Optional.of(
                found(
                    line, match, WORDING.formatted(
                        PolishReferenceMessage.UNIT_DESIGNATION, language, match.group(), unit.unit().keyword(),
                        PolishLegalNotation.designationExample(unit.unit().designation())
                    ), Optional.empty()
                )
            );
        }
        String canonical = canonical(line, unit);
        return canonical.equals(SPACES.matcher(match.group()).replaceAll(" ")) ? Optional.empty()
            : Optional.of(
                found(
                    line, match, WORDING.formatted(CommonMessage.WRITE_INSTEAD, language, canonical, match.group()),
                    Optional.of(canonical)
                )
            );
    }

    private static String canonical(LegalReferenceWording line, LegalUnitSpan unit) {
        String text = line.text();
        String canonical = SPACES.matcher(unit.canonical()).replaceAll(" ");
        boolean opening = SentenceOpening.at(line, unit.match().start());
        String label = unit.match().group("label");
        boolean capital = opening && unit.unit().rejected().stream().anyMatch(
            form -> form.writes(label) && ("mid-sentence".equals(form.context()) || form.fullWord())
        );
        String labelled = capital ? canonical.substring(0, 1).toUpperCase(Locale.ROOT) + canonical.substring(1)
            : canonical;
        return ReferencedAct.enclosing(text, unit) ? labelled + ")" : labelled;
    }

    private static Stream<Finding> phrases(LegalReferenceWording line, LegalUnitSpan unit, Language language) {
        return PolishLegalNotation.rejectedPhrases().stream().flatMap(
            form -> Pattern.compile("(?U)\\G\\s+(?<phrase>" + form.pattern() + ")")
                .matcher(line.text()).region(unit.match().end(), line.text().length()).results()
                .map(match -> phrase(line, match, form, language))
        );
    }

    private static Finding phrase(
        LegalReferenceWording line, MatchResult match, RejectedUnitPhrase form, Language language
    ) {
        return found(line, match, WORDING.formatted(form.reason(), language, form.form()), Optional.empty());
    }

    private static Optional<Finding> order(
        LegalReferenceWording line, List<LegalUnitSpan> preceding, LegalUnitSpan after, Language language
    ) {
        LegalUnitSpan before = preceding.getLast();
        if (!adjacent(line, before, after) || before.unit().order() < after.unit().order()) {
            return Optional.empty();
        }
        return repeated(line, preceding, after, language).or(
            () -> {
                String hierarchy = PolishLegalNotation.units().stream().map(LegalUnit::keyword).collect(
                    Collectors.joining(" ")
                );
                return Optional.of(
                    found(
                        line, after.match(), WORDING.formatted(PolishReferenceMessage.UNIT_ORDER, language, hierarchy),
                        Optional.empty()
                    )
                );
            }
        );
    }

    /*
     * In "art. 33 ust. 1 oraz 34 ust. 1" the list after "ust." swallows "34", which the second "ust."
     * shows to be an article. The broader label written earlier in the same reference is the one the
     * author left out.
     */
    private static Optional<Finding> repeated(
        LegalReferenceWording line, List<LegalUnitSpan> preceding, LegalUnitSpan after, Language language
    ) {
        LegalUnitSpan before = preceding.getLast();
        List<String> designations = before.designations();
        if (designations.size() < 2) {
            return Optional.empty();
        }
        int at = preceding.size() - 1;
        while (at > 0 && adjacent(line, preceding.get(at - 1), preceding.get(at))) {
            at -= 1;
        }
        return preceding.subList(at, preceding.size() - 1).reversed().stream()
            .filter(unit -> unit.unit().order() < after.unit().order()).findFirst().map(
                parent -> {
                    String item = designations.getLast();
                    int end = before.match().end("designation");
                    return new Finding(
                        line.span(end - item.length(), end),
                        WORDING.formatted(PolishReferenceMessage.UNIT_REPEAT, language, parent.unit().keyword(), item),
                        Optional.empty()
                    );
                }
            );
    }

    private static boolean adjacent(LegalReferenceWording line, LegalUnitSpan before, LegalUnitSpan after) {
        return line.text().substring(before.match().end(), after.match().start()).matches("(?U)\\s*");
    }

    private static Optional<Finding> period(
        LegalReferenceWording line, LegalUnitSpan before, LegalUnitSpan after, Language language
    ) {
        if (!before.strayPeriodBefore(line.text(), after)) {
            return Optional.empty();
        }
        String designation = before.match().group("designation");
        int end = before.match().end();
        return Optional.of(
            new Finding(
                line.span(end, end + 1), WORDING.formatted(PolishReferenceMessage.UNIT_PERIOD, language, designation),
                Optional.of("")
            )
        );
    }

    /**
     * The source line a native section heading is written on.
     *
     * @param path   the file holding the heading
     * @param number the one-based line within that file
     */
    private record HeadingLine(Path path, int number) {
    }
}
