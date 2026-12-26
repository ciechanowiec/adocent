package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishReferenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.LegalField;
import eu.ciechanowiec.adocent.facts.term.LegalType;
import eu.ciechanowiec.adocent.notation.CaseSignature;
import eu.ciechanowiec.adocent.notation.CaseSignatures;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.rule.wording.MonospacedSignatures;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Polish case citations retain a native signature alone in parentheses immediately after the date.
 *
 * <p>A signature is written as plain text, so a monospaced span holding a recognized signature and
 * nothing else is reported with the plain form.
 */
record CaseCitation() implements BuiltInCheck {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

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
        Language language = parsed.document().language();
        Stream<Finding> monospaced = new MonospacedSignatures(parsed).findings(
            _ -> true, WORDING.text(PolishReferenceMessage.SIGNATURE_MONOSPACE, language)
        ).stream();
        return Stream.concat(
            Stream.concat(LegalReferenceWording.in(parsed).stream(), LegalReferenceWording.locators(parsed))
                .flatMap(wording -> Stream.concat(signatures(wording, language), names(wording, names, language))),
            monospaced
        ).distinct().toList();
    }

    private static Stream<Finding> signatures(LegalReferenceWording wording, Language language) {
        return new CaseSignatures(wording.text()).candidates().stream()
            .flatMap(signature -> finding(wording, signature, language).stream());
    }

    private static Optional<Finding> finding(
        LegalReferenceWording wording, CaseSignature signature, Language language
    ) {
        Optional<Finding> incomplete = completeness(wording, signature, language);
        if (incomplete.isPresent()) {
            return incomplete;
        }
        return placement(wording, signature, language);
    }

    private static Optional<Finding> placement(
        LegalReferenceWording wording, CaseSignature signature, Language language
    ) {
        MatchResult match = signature.match();
        String canonical = signature.canonical().orElseThrow();
        if (!canonical.equals(match.group())) {
            return Optional.of(
                new Finding(
                    wording.span(match.start(), match.end()),
                    WORDING.formatted(PolishReferenceMessage.SIGNATURE_OFFICIAL, language, canonical),
                    Optional.of(canonical)
                )
            );
        }
        String before = wording.text().substring(0, match.start()).stripTrailing();
        String after = wording.text().substring(match.end()).stripLeading();
        return after.startsWith(")") && dated(before, !wording.note()) ? Optional.empty() : Optional.of(
            new Finding(
                wording.span(match.start(), match.end()),
                WORDING.text(PolishReferenceMessage.SIGNATURE_PLACEMENT, language), Optional.empty()
            )
        );
    }

    private static Optional<Finding> completeness(
        LegalReferenceWording wording, CaseSignature signature, Language language
    ) {
        MatchResult match = signature.match();
        if (!signature.validNumerals()) {
            return Optional.of(
                new Finding(
                    wording.span(match.start(), match.end()),
                    WORDING.text(PolishReferenceMessage.SIGNATURE_ROMAN_NUMERAL, language),
                    Optional.empty()
                )
            );
        }
        return identified(wording, signature, language);
    }

    private static Optional<Finding> identified(
        LegalReferenceWording wording, CaseSignature signature, Language language
    ) {
        MatchResult match = signature.match();
        if (!signature.dated()) {
            return Optional.of(
                new Finding(
                    wording.span(match.start(), match.end()),
                    WORDING.formatted(PolishReferenceMessage.SIGNATURE_YEAR, language, match.group()), Optional.empty()
                )
            );
        }
        return signature.canonical().isEmpty() ? Optional.of(
            new Finding(
                wording.span(match.start(), match.end()),
                WORDING.text(PolishReferenceMessage.SIGNATURE_AMBIGUOUS, language),
                Optional.empty()
            )
        ) : Optional.empty();
    }

    private static boolean dated(String before, boolean dateRuleApplies) {
        boolean named = DATED.matcher(before).results().anyMatch(
            date -> DateNotation.partial(date.group("date").replaceAll("\\h+", " "), Language.POLISH)
        );
        boolean numeric = dateRuleApplies && NUMERIC_DATE.matcher(before).find();
        return named || numeric;
    }

    private static Stream<Finding> names(LegalReferenceWording wording, List<String> names, Language language) {
        return names.stream().flatMap(
            name -> Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(name) + "(?![\\p{L}\\p{N}_])")
                .matcher(wording.text()).results().map(
                    match -> new Finding(
                        wording.span(match.start(), match.end()),
                        WORDING.formatted(PolishReferenceMessage.EU_CASE_NAME, language, name),
                        Optional.of("_" + name + "_")
                    )
                )
        );
    }
}
