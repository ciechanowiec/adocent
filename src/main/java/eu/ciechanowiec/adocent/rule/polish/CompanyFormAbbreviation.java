package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.CaseSignatures;
import eu.ciechanowiec.adocent.notation.CompanyForm;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Statutory company forms retain their punctuation, spacing and sentence-sensitive capitalization.
 *
 * <p>A recognized case signature, such as {@code III SA/Wa 1062/24}, names a court repertory with the
 * same letters as a bare company form, so its letters are never read as a company.
 */
record CompanyFormAbbreviation() implements BuiltInCheck {

    private static final Pattern COMPANY = Pattern.compile(
        "(?U)(?:\\b\\p{Lu}[\\p{Lu}\\p{N}&-]+|\\b[Ss]pół(?:ka|ki|ce|kę|ką|ek|kom|kami|kach)"
            + "(?:\\s+\\p{Lu}[\\p{L}\\p{N}-]*)*)\\s+$", Pattern.UNICODE_CASE
    );

    private static final Pattern SHORT_EXPANSION = Pattern.compile("(?U)(\\p{L}+\\s+\\p{L}+)\\s+\\((\\p{Lu}{2})\\)");

    private static final Pattern SHORT_REVERSED = Pattern.compile("(?U)\\b(\\p{Lu}{2})\\s+\\((\\p{L}+\\s+\\p{L}+)\\)");

    @Override
    public RuleId id() {
        return PolishChecks.rule("CompanyFormAbbreviation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<LegalReferenceWording> wordings = LegalReferenceWording.in(parsed);
        List<ActOccurrence> acts = new ActOccurrences(parsed).all().stream()
            .filter(occurrence -> occurrence.introduction().isPresent()).toList();
        Set<String> introduced = Stream.concat(
            wordings.stream().flatMap(wording -> AcronymExpansions.in(wording.text()).stream()),
            wordings.stream().flatMap(CompanyFormAbbreviation::shortExpansions)
        ).filter(term -> acts.stream().noneMatch(act -> act.token().written().equals(term)))
            .collect(Collectors.toUnmodifiableSet());
        return wordings.stream().flatMap(
            wording -> PolishLegalNotation.companyForms().stream()
                .flatMap(form -> findings(wording, form, introduced))
        ).toList();
    }

    private static Stream<Finding> findings(LegalReferenceWording wording, CompanyForm form, Set<String> introduced) {
        CaseSignatures signatures = new CaseSignatures(wording.text());
        return form.rejectedIn(wording.text()).stream()
            .filter(match -> signatures.outside(match.start(), match.end()))
            .filter(match -> !form.ambiguous() || company(wording, match, introduced))
            .filter(match -> !capitalizedOpening(wording, match, form))
            .map(
                match -> new Finding(
                    wording.span(match.start(), match.end()),
                    "Write '%s' instead of '%s' for %s; %s permits this abbreviation".formatted(
                        form.abbreviation(), match.group(), form.form(), form.basis()
                    ), Optional.of(form.abbreviation())
                )
            );
    }

    private static boolean company(LegalReferenceWording wording, MatchResult match, Set<String> introduced) {
        return COMPANY.matcher(wording.text().substring(0, match.start())).find()
            && !introduced.contains(match.group().replace(".", "").replaceAll("(?U)\\s", "").toUpperCase(Locale.ROOT));
    }

    private static Stream<String> shortExpansions(LegalReferenceWording wording) {
        return Stream.concat(
            SHORT_EXPANSION.matcher(wording.text()).results()
                .filter(match -> AcronymExpansions.matches(match.group(1), match.group(2))).map(
                    match -> match.group(2)
                ),
            SHORT_REVERSED.matcher(wording.text()).results()
                .filter(match -> AcronymExpansions.matches(match.group(2), match.group(1))).map(match -> match.group(1))
        );
    }

    private static boolean capitalizedOpening(LegalReferenceWording wording, MatchResult match, CompanyForm form) {
        String capitalized = form.abbreviation().substring(0, 1).toUpperCase(Locale.ROOT)
            + form.abbreviation().substring(1);
        String prefix = wording.text().substring(0, match.start());
        boolean beginning = prefix.matches("(?U)[=*.\\s]*");
        boolean afterSentence = prefix.matches("(?Us).*[.!?]\\s*") && !new ActAbbreviationCandidate(prefix).endsHere();
        boolean opening = beginning || afterSentence;
        return match.group().replaceAll("(?U)\\s+", " ").equals(capitalized) && opening;
    }
}
