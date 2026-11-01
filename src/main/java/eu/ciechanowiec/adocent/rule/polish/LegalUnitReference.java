package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.notation.RejectedUnitForm;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.nio.file.Path;
import java.util.List;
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

    private static final Pattern SPACES = Pattern.compile("(?U)\\s+");

    private static final Pattern LABEL_PREFIX = Pattern.compile("(?U)[=#\\s\\x{0}]*");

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
        return LegalReferenceWording.in(parsed).stream().filter(wording -> !ownLabel(wording, headings))
            .flatMap(LegalUnitReference::on).distinct().toList();
    }

    /*
     * A heading made of nothing but one statutory unit, such as "== Art. 27.", labels the provision
     * below it rather than citing one. A heading with any other wording remains checked.
     */
    private static boolean ownLabel(LegalReferenceWording wording, Set<HeadingLine> headings) {
        SourceSpan line = wording.span(0, 0);
        List<LegalUnitSpan> units = new LegalReferenceGrammar(wording.text()).units();
        return headings.contains(new HeadingLine(line.path(), line.startLine())) && units.size() == 1
            && bare(wording.text(), units.getFirst());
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

    private static Stream<Finding> on(LegalReferenceWording line) {
        List<LegalUnitSpan> units = new LegalReferenceGrammar(line.text()).units();
        Stream<Finding> spelling = units.stream().flatMap(unit -> spelling(line, unit).stream());
        Stream<Finding> phrases = units.stream().flatMap(unit -> phrases(line, unit));
        Stream<Finding> order = IntStream.range(1, units.size())
            .mapToObj(at -> order(line, units.get(at - 1), units.get(at))).flatMap(Optional::stream);
        return Stream.concat(
            Stream.concat(spelling, Stream.concat(phrases, order)), new ReferencedAct(line, units).missing()
        );
    }

    private static Optional<Finding> spelling(LegalReferenceWording line, LegalUnitSpan unit) {
        MatchResult match = unit.match();
        if (!unit.validDesignations()) {
            return Optional.of(
                found(
                    line, match, "'%s' needs a designation in the form '%s %s'".formatted(
                        match.group(), unit.unit().keyword(), PolishLegalNotation.designationExample(
                            unit.unit().designation()
                        )
                    ), Optional.empty()
                )
            );
        }
        String canonical = canonical(line.text(), unit);
        return canonical.equals(SPACES.matcher(match.group()).replaceAll(" ")) ? Optional.empty()
            : Optional.of(
                found(
                    line, match, "Write '%s' instead of '%s'".formatted(canonical, match.group()), Optional.of(
                        canonical
                    )
                )
            );
    }

    private static String canonical(String text, LegalUnitSpan unit) {
        String canonical = SPACES.matcher(unit.canonical()).replaceAll(" ");
        String prefix = text.substring(0, unit.match().start());
        boolean opening = prefix.isBlank() || sentenceEnded(prefix)
            || prefix.matches("(?U)[=*.\\s]*");
        boolean capital = opening && unit.unit().rejected().stream().anyMatch(
            form -> "mid-sentence".equals(form.context()) && form.form().equals(unit.match().group("label"))
        );
        String labelled = capital ? unit.match().group("label") + canonical.substring(unit.unit().keyword().length())
            : canonical;
        return enclosing(text, unit) ? labelled + ")" : labelled;
    }

    private static boolean sentenceEnded(String prefix) {
        return prefix.matches("(?Us).*[.!?]\\s*") && !new ActAbbreviationCandidate(prefix).endsHere();
    }

    private static boolean enclosing(String text, LegalUnitSpan unit) {
        String designation = unit.match().group("designation");
        String prefix = text.substring(0, unit.match().start());
        return designation.endsWith(")") && !designation.matches(".*[0-9]\\([0-9]+\\)$")
            && prefix.lastIndexOf('(') > prefix.lastIndexOf(')');
    }

    private static Stream<Finding> phrases(LegalReferenceWording line, LegalUnitSpan unit) {
        return PolishLegalNotation.rejectedPhrases().stream().flatMap(
            form -> Pattern.compile("(?U)\\G\\s+(?<phrase>" + form.pattern() + ")")
                .matcher(line.text()).region(unit.match().end(), line.text().length()).results()
                .map(match -> phrase(line, match, form))
        );
    }

    private static Finding phrase(LegalReferenceWording line, MatchResult match, RejectedUnitForm form) {
        return found(line, match, "Replace '%s' with %s".formatted(form.form(), form.canonical()), Optional.empty());
    }

    private static Optional<Finding> order(LegalReferenceWording line, LegalUnitSpan before, LegalUnitSpan after) {
        boolean adjacent = line.text().substring(before.match().end(), after.match().start()).matches("(?U)\\s*");
        if (!adjacent || before.unit().order() < after.unit().order()) {
            return Optional.empty();
        }
        String hierarchy = PolishLegalNotation.units().stream().map(LegalUnit::keyword).collect(
            Collectors.joining(" ")
        );
        return Optional.of(
            found(
                line, after.match(), "Write legal units once each in this order: '" + hierarchy + "'", Optional.empty()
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
