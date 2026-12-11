package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.prose.TechnicalToken;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.LanguageToolMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.languagetool.rules.RuleMatch;

/**
 * The technical literals of one sentence, such as a file name or an option written as prose.
 *
 * <p>A file name such as {@code KSeF.Client.Tests.Core\E2E\KsefTokenE2ETests.cs} written outside
 * monospace is one defect: the guideline sets a technical literal in monospace. The spelling rules
 * read it as several words and object to each piece they do not know, with corrections and language
 * marks that would break the name. Their objections inside one literal are therefore reported once,
 * over the whole literal, with the repair it needs and no correction. What counts as a literal is
 * what {@link TechnicalToken} describes. A misspelled word outside a literal keeps its message.
 *
 * <p>A part of a path may be a name of capitalized words, as in {@code SOFTWARE\PROKOM Software
 * SA\Płatnik}, or a placeholder in brackets, as in {@code Płatnik\[version]\Admin}. The literals on
 * both sides of such a part are one literal, and the finding shows it whole. The words of a
 * placeholder say what stands there, so their own spelling findings remain. A misspelled word of the
 * document's language inside a literal is named in the finding's message with its correction, as
 * {@link LiteralTypo} describes, so the one finding over the literal still reports it.
 *
 * <p>The rule asking for a space between two sentences reads a period inside a name joined at least
 * twice, and the period of an abbreviation such as {@code Dz.U.}, as the end of a sentence. Neither
 * ends one, so the objection is dropped there.
 *
 * @param written  the sentence as the sources hold it
 * @param tokens   the technical literals of the sentence
 * @param language the language of the checked text, which words the findings
 */
record TechnicalLiterals(String written, List<TechnicalToken> tokens, Language language) {

    private static final Set<String> SPELLING = Set.of(
        "MORFOLOGIK_RULE_EN_US", "MORFOLOGIK_RULE_PL_PL", "NIETYPOWA_KOMBINACJA_DUZYCH_I_MALYCH_LITER"
    );

    private static final String SPACING = "SENTENCE_WHITESPACE";

    private static final String BACKSLASH = "\\";

    private static final Pattern NAMED_END = Pattern.compile("\\\\\\p{Lu}[\\p{L}\\p{N}]*$");

    private static final Pattern NAMED_GAP = Pattern.compile(" (?:\\p{Lu}[\\p{L}\\p{N}]* )*");

    private static final Pattern NAMED_START = Pattern.compile("\\p{Lu}[\\p{L}\\p{N}]*\\\\");

    private static final Pattern PLACEHOLDER = Pattern.compile("\\[[^\\[\\]]+]");

    TechnicalLiterals {
        tokens = List.copyOf(tokens);
    }

    TechnicalLiterals(String written, Language language) {
        this(
            written, joined(written, TechnicalToken.in(written).stream().filter(TechnicalToken::literal).toList()),
            language
        );
    }

    /**
     * Keeps a match unless it asks for a space after a period that ends no sentence.
     *
     * @param match the match to judge, located on the sentence as written
     * @return whether the match remains a finding
     */
    boolean keeps(RuleMatch match) {
        return !SPACING.equals(match.getRule().getId()) || !TechnicalToken.joining(this.written(), match.getFromPos());
    }

    /**
     * Reports the spelling objections inside each literal once, over the whole literal.
     *
     * @param matches the matches of the sentence, located on the sentence as written
     * @return each match with the message it is reported with when that is not its own
     */
    List<SpelledMatch> spelled(Collection<RuleMatch> matches) {
        Map<TechnicalToken, List<String>> typos = new HashMap<>();
        matches.forEach(
            match -> this.literal(match).ifPresent(
                literal -> LiteralTypo.of(this.written(), match, this.language())
                    .ifPresent(typo -> typos.computeIfAbsent(literal, _ -> new ArrayList<>()).add(typo))
            )
        );
        List<SpelledMatch> spelled = new ArrayList<>();
        Collection<TechnicalToken> reported = new HashSet<>();
        matches.forEach(match -> this.spelled(match, typos, spelled, reported));
        return List.copyOf(spelled);
    }

    private void spelled(
        RuleMatch match, Map<TechnicalToken, List<String>> typos, Collection<SpelledMatch> spelled,
        Collection<TechnicalToken> reported
    ) {
        Optional<TechnicalToken> literal = this.literal(match);
        if (literal.isEmpty()) {
            spelled.add(new SpelledMatch(match, Optional.empty()));
        } else if (reported.add(literal.get())) {
            spelled.add(this.whole(match, literal.get(), typos.getOrDefault(literal.get(), List.of())));
        }
    }

    private Optional<TechnicalToken> literal(RuleMatch match) {
        return SPELLING.contains(match.getRule().getId())
            ? this.tokens().stream()
                .filter(token -> token.holds(match.getFromPos(), match.getToPos()) && !this.placed(token, match))
                .findFirst()
            : Optional.empty();
    }

    /*
     * The words of a placeholder are prose that says what stands in that part of the path, so a
     * misspelling there keeps its own finding.
     */
    private boolean placed(TechnicalToken literal, RuleMatch match) {
        return PLACEHOLDER.matcher(this.written()).region(literal.start(), literal.end()).results()
            .anyMatch(bracket -> bracket.start() <= match.getFromPos() && match.getToPos() <= bracket.end());
    }

    private SpelledMatch whole(RuleMatch match, TechnicalToken literal, List<String> typos) {
        match.setOffsetPosition(literal.start(), literal.end());
        match.setSuggestedReplacements(List.of());
        String said = WordingCatalog.carried().formatted(
            LanguageToolMessage.TECHNICAL_LITERAL, this.language(), literal.shown()
        );
        return new SpelledMatch(
            match, Optional.of(typos.isEmpty() ? said : said + "; " + String.join("; ", typos))
        );
    }

    /*
     * Two literals of a path make one when what stands between them is a part of that path: a name
     * of capitalized words, as in PROKOM Software SA, or a placeholder in brackets, as in
     * \[version]\.
     */
    private static List<TechnicalToken> joined(String written, List<TechnicalToken> literals) {
        List<TechnicalToken> joined = new ArrayList<>();
        literals.forEach(literal -> join(written, joined, literal));
        return List.copyOf(joined);
    }

    private static void join(String written, List<TechnicalToken> joined, TechnicalToken literal) {
        if (joined.isEmpty() || !part(written, joined.getLast(), literal)) {
            joined.add(literal);
            return;
        }
        TechnicalToken first = joined.removeLast();
        joined.add(new TechnicalToken(first.start(), literal.end(), written.substring(first.start(), literal.end())));
    }

    private static boolean part(String written, TechnicalToken before, TechnicalToken after) {
        String between = written.substring(before.end(), after.start());
        String gap = new TechnicalToken(0, between.length(), between).shown();
        boolean named = NAMED_END.matcher(before.shown()).find() && NAMED_GAP.matcher(gap).matches()
            && NAMED_START.matcher(after.shown()).lookingAt();
        boolean placeholder = before.shown().endsWith(BACKSLASH) && PLACEHOLDER.matcher(gap).matches()
            && after.shown().startsWith(BACKSLASH);
        return named || placeholder;
    }
}
