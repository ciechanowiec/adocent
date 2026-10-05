package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.ReferenceNaming;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.vocabulary.TermText.ItalicSpan;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A marked action label beside the kind of control carrying it.
 *
 * <p>A button named Sign in retains its imperative wording when a sentence names that button.
 * Removing the italic delimiters loses that distinction. Polish labels likewise retain their
 * initial capital and reflexive ending, and their verbs do not become predicates of the surrounding
 * sentence. Only the demonstrated rules read these boundaries; other findings retain their scope.
 */
@UtilityClass
final class MarkedControlLabel {

    /**
     * Keeps findings that do not mistake a marked control label for surrounding prose.
     *
     * @param naming the rendered sentence and its original source mapping
     * @param match  the upstream match in rendered coordinates
     * @return whether the match remains a finding
     */
    static boolean keeps(ReferenceNaming naming, RuleMatch match) {
        int from = naming.at(match.getFromPos());
        int until = naming.past(match.getToPos());
        return switch (match.getRule().getId()) {
            case null -> throw new IllegalStateException("A LanguageTool match has no rule identity");
            case "SIGN_UP_HYPHEN", "VERB_NOUN_CONFUSION" -> labels(naming, Language.ENGLISH).stream()
                .noneMatch(span -> span.start() == from && span.end() == until);
            case "SIE_SENT_END" -> labels(naming, Language.POLISH).stream()
                .noneMatch(span -> span.contains(from, until));
            case "ZBEDNA_WIELKA_LITERA_TY" -> labels(naming, Language.POLISH).stream()
                .noneMatch(span -> span.start() == from && span.contains(from, until));
            case "ZDANIA_ZLOZONE" -> !separatePredicates(naming, match);
            default -> true;
        };
    }

    private static List<ItalicSpan> labels(ReferenceNaming naming, Language language) {
        return new ControlLabels(naming.text(), language).all();
    }

    private static boolean separatePredicates(ReferenceNaming naming, RuleMatch match) {
        if (!"ZDANIA_ZLOZONE[1]".equals(match.getRule().getFullId())) {
            return false;
        }
        List<AnalyzedTokenReadings> verbs = PatternTokens.of(match).stream()
            .filter(token -> token.hasPosTagStartingWith("verb:"))
            .filter(token -> !token.hasPosTagStartingWith("verb:inf")).toList();
        List<ItalicSpan> labels = labels(naming, Language.POLISH);
        return verbs.size() == 2 && verbs.stream().filter(token -> inside(naming, match, labels, token)).count() == 1;
    }

    private static boolean inside(
        ReferenceNaming naming, RuleMatch match, List<ItalicSpan> labels, AnalyzedTokenReadings token
    ) {
        int offset = match.getFromPos() - match.getFromPosSentence();
        int from = naming.at(offset + token.getStartPos());
        int until = naming.past(offset + token.getEndPos());
        return labels.stream().anyMatch(span -> span.contains(from, until));
    }
}
