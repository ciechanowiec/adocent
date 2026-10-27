package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.LegalField;
import eu.ciechanowiec.adocent.facts.LegalType;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.notation.CaseSignature;
import eu.ciechanowiec.adocent.notation.CaseSignatures;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Polish case citations retain a native signature alone in parentheses immediately after the date. */
record CaseCitation() implements BuiltInCheck {

    private static final Pattern DATED = Pattern.compile(
        "(?U)\\bz(?:\\s+dnia)?\\s+(?<date>[0-9]{1,2}\\s+\\p{L}+\\s+[0-9]{4})\\s+r\\.\\s*\\($"
    );

    private static final Pattern NUMERIC_DATE = Pattern.compile(
        "(?U)\\bz(?:\\s+dnia)?\\s+[0-9]{1,4}[./-][0-9]{1,2}[./-][0-9]{2,4}\\s+r\\.\\s*\\($"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("CaseCitation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<String> names = parsed.document().markup().bibliography().stream()
            .filter(entry -> entry.type().filter(type -> type == LegalType.EU_RULING).isPresent())
            .map(entry -> entry.fields().getOrDefault(LegalField.CASE_NAME, ""))
            .filter(name -> !name.isBlank()).distinct().toList();
        return Stream.concat(LegalReferenceWording.in(parsed).stream(), locators(parsed))
            .flatMap(wording -> Stream.concat(signatures(wording), names(wording, names))).distinct().toList();
    }

    private static Stream<LegalReferenceWording> locators(ParsedDocument parsed) {
        AuthorWording author = new AuthorWording(parsed);
        return new CitationReading(parsed).citations().stream().flatMap(
            note -> note.items().stream().filter(item -> item.locator().isPresent()).map(
                item -> new LegalReferenceWording(
                    note.source(), author.inline(item.locator().orElseThrow()), item.locatorOffset().orElseThrow(), true
                )
            )
        );
    }

    private static Stream<Finding> signatures(LegalReferenceWording wording) {
        return new CaseSignatures(wording.text()).candidates().stream()
            .flatMap(signature -> finding(wording, signature).stream());
    }

    private static Optional<Finding> finding(LegalReferenceWording wording, CaseSignature signature) {
        MatchResult match = signature.match();
        Optional<Finding> incomplete = completeness(wording, signature);
        if (incomplete.isPresent()) {
            return incomplete;
        }
        String canonical = signature.canonical().orElseThrow();
        if (!canonical.equals(match.group())) {
            return Optional.of(
                new Finding(
                    wording.span(match.start(), match.end()),
                    "Write the case signature in its official form: '%s'".formatted(canonical), Optional.of(canonical)
                )
            );
        }
        String before = wording.text().substring(0, match.start()).stripTrailing();
        String after = wording.text().substring(match.end()).stripLeading();
        return after.startsWith(")") && dated(before, !wording.note()) ? Optional.empty() : Optional.of(
            new Finding(
                wording.span(match.start(), match.end()),
                "Put the case signature alone in parentheses immediately after 'z D MMMM YYYY r.'", Optional.empty()
            )
        );
    }

    private static Optional<Finding> completeness(LegalReferenceWording wording, CaseSignature signature) {
        MatchResult match = signature.match();
        if (!signature.validNumerals()) {
            return Optional.of(
                new Finding(
                    wording.span(match.start(), match.end()),
                    "The case signature contains a malformed Roman numeral; copy the issuing court's exact division or sequence",
                    Optional.empty()
                )
            );
        }
        if (!signature.dated()) {
            return Optional.of(
                new Finding(
                    wording.span(match.start(), match.end()),
                    "The case signature '%s' needs its two-digit year after '/'".formatted(match.group()), Optional
                        .empty()
                )
            );
        }
        if (signature.canonical().isEmpty()) {
            return Optional.of(
                new Finding(
                    wording.span(match.start(), match.end()),
                    "This signature matches different official repertory spellings; copy the issuing court's exact case number",
                    Optional.empty()
                )
            );
        }
        return Optional.empty();
    }

    private static boolean dated(String before, boolean dateRuleApplies) {
        return DATED.matcher(before).results().anyMatch(
            date -> DateNotation.partial(date.group("date").replaceAll("\\h+", " "), Language.POLISH)
        ) || (dateRuleApplies && NUMERIC_DATE.matcher(before).find());
    }

    private static Stream<Finding> names(LegalReferenceWording wording, List<String> names) {
        return names.stream().flatMap(
            name -> Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(name) + "(?![\\p{L}\\p{N}_])")
                .matcher(wording.text()).results().map(
                    match -> new Finding(
                        wording.span(match.start(), match.end()),
                        "Write the recorded EU case name '%s' in italics".formatted(name), Optional.of("_" + name + "_")
                    )
                )
        );
    }
}
