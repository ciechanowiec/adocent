package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.LegalProseWording;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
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
        )
            .map(LegalReplacement::expression).collect(Collectors.joining("|")),
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Pattern QUOTED = Pattern.compile(
        "\"[^\"]*\"|\\u201e[^\\u201d\\u201c]*[\\u201d\\u201c]|\\u201c[^\\u201d]*\\u201d"
            + "|(?<![\\p{L}\\p{M}\\p{N}_])'[^']*'(?![\\p{L}\\p{M}\\p{N}_])"
            + "|[\\u2018\\u201a][^\\u2019]*\\u2019"
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("LegalLatin");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return LegalReferenceWording.acrossLanguages(parsed).stream().flatMap(this::findings).toList();
    }

    private Stream<Finding> findings(LegalReferenceWording wording) {
        String text = QUOTED.matcher(wording.text()).replaceAll(match -> "\0".repeat(match.group().length()));
        return EXPRESSIONS.matcher(text).results()
            .filter(match -> this.vocabulary().outsideName(wording.text(), match.start(), match.end()))
            .map(match -> finding(wording, match));
    }

    private static Finding finding(LegalReferenceWording wording, MatchResult match) {
        String written = match.group().replaceAll("(?U)\\s+", " ");
        LegalReplacement entry = REPLACEMENTS.stream().filter(item -> item.source().equalsIgnoreCase(written))
            .findFirst().orElseThrow();
        return new Finding(
            wording.span(match.start(), match.end()), message(entry, written), Optional.of(entry.replacement())
        );
    }

    private static String message(LegalReplacement entry, String written) {
        WordingCatalog wording = WordingCatalog.carried();
        return wording.text(LegalProseWording.REPLACEMENT, Language.POLISH).formatted(written, entry.replacement())
            + entry.note().map(note -> " " + wording.text(note, Language.POLISH)).orElse("");
    }

}
