package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import eu.ciechanowiec.adocent.notation.LegalReplacement;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Catalogued Latin expressions and English legal loans have Polish equivalents.
 *
 * @param vocabulary the exact names the project declares
 */
record LegalLatin(Vocabulary vocabulary) implements BuiltInCheck {

    private static final List<LegalReplacement> REPLACEMENTS = PolishLegalNotation.replacements();

    private static final Pattern EXPRESSIONS = Pattern.compile(
        REPLACEMENTS.stream().sorted(
            Comparator.comparingInt((LegalReplacement entry) -> entry.source().length()).reversed()
        ).map(LegalReplacement::expression).collect(Collectors.joining("|")),
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("LegalLatin");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return LegalReferenceWording.acrossLanguages(parsed).stream()
            .flatMap(wording -> this.findings(wording, language)).toList();
    }

    private Stream<Finding> findings(LegalReferenceWording wording, Language language) {
        String text = new LegalQuotedWording(wording.text()).masked();
        return EXPRESSIONS.matcher(text).results()
            .filter(match -> this.vocabulary().outsideName(wording.text(), match.start(), match.end()))
            .map(match -> finding(wording, match, language));
    }

    private static Finding finding(LegalReferenceWording wording, MatchResult match, Language language) {
        String written = match.group().replaceAll("(?U)\\s+", " ");
        LegalReplacement entry = REPLACEMENTS.stream().filter(item -> item.source().equalsIgnoreCase(written))
            .findFirst().orElseThrow();
        return new Finding(
            wording.span(match.start(), match.end()), message(entry, written, language), Optional.of(
                entry.replacement()
            )
        );
    }

    private static String message(LegalReplacement entry, String written, Language language) {
        WordingCatalog wording = WordingCatalog.carried();
        return wording.formatted(LegalProseWording.REPLACEMENT, language, written, entry.replacement())
            + entry.note().map(note -> " " + wording.text(note, language)).orElse("");
    }
}
