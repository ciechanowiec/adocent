package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.wording.ReferenceNaming;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.token.PatternTokens;
import eu.ciechanowiec.adocent.vocabulary.TermText.ItalicSpan;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.languagetool.AnalyzedTokenReadings;
import org.languagetool.rules.RuleMatch;

/**
 * A marked action label beside the kind of control carrying it.
 *
 * <p>A button named Sign in retains its imperative wording when a sentence names that button.
 * Removing the italic delimiters loses that distinction. Polish labels likewise retain their
 * initial capital and reflexive ending, and their verbs do not become predicates of the surrounding
 * sentence. Only the demonstrated rules read these boundaries. Other findings retain their scope.
 *
 * <p>The comparison of Polish clauses also reads an italic section title named after the noun
 * {@code sekcja}, as {@link SectionTitles} describes, because the verb of such a title is no more a
 * predicate of the sentence than the verb of a label. A title is read in every part of that
 * comparison that pairs two verbs, including the parts pairing a verb with the future {@code będzie},
 * as in {@code w sekcji _Ile będziesz czekać_}. A label keeps the part it was demonstrated for, which
 * pairs two verbs, and the counterpart of that part, which pairs an impersonal predicative such as
 * {@code można} or {@code trzeba} with a verb, as in
 * {@code Status można sprawdzić w zakładce _Zarządzaj adresami_}. Such a predicative counts as a
 * predicate of the sentence wherever a title or label is read.
 */
@UtilityClass
final class MarkedControlLabel {

    private static final Set<String> LABEL_PATTERNS = Set.of("ZDANIA_ZLOZONE[1]", "ZDANIA_ZLOZONE[3]");

    private static final String MISSING_ID = "A LanguageTool match has no rule identity";

    private static final String PREDICATIVE = "pred";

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
            case null -> throw new IllegalStateException(MISSING_ID);
            case "SIGN_UP_HYPHEN", "VERB_NOUN_CONFUSION" -> labels(naming, Language.ENGLISH).stream()
                .noneMatch(span -> span.start() == from && span.end() == until);
            default -> keepsPolish(naming, match, from, until);
        };
    }

    private static boolean keepsPolish(ReferenceNaming naming, RuleMatch match, int from, int until) {
        return switch (match.getRule().getId()) {
            case null -> throw new IllegalStateException(MISSING_ID);
            case "SIE_SENT_END" -> labels(naming, Language.POLISH).stream()
                .noneMatch(span -> span.contains(from, until));
            case "ZBEDNA_WIELKA_LITERA_TY" -> labels(naming, Language.POLISH).stream()
                .noneMatch(span -> span.start() == from && span.contains(from, until));
            case "ZDANIA_ZLOZONE" -> !separatePredicates(naming, match);
            default -> true;
        };
    }

    private static List<ItalicSpan> labels(ReferenceNaming naming, Language language) {
        return located(naming, shown -> new ControlLabels(shown, language).all());
    }

    private static List<ItalicSpan> located(ReferenceNaming naming, Function<String, List<ItalicSpan>> reading) {
        // Resolve reference wording with italics intact, then return the spans to source coordinates.
        ReferenceNaming marked = new ReferenceNaming(naming.text(), naming.anchors());
        return reading.apply(marked.shown()).stream()
            .map(span -> new ItalicSpan(marked.at(span.start()), marked.past(span.end()))).toList();
    }

    private static boolean separatePredicates(ReferenceNaming naming, RuleMatch match) {
        List<ItalicSpan> titles = located(naming, shown -> new SectionTitles(shown).all());
        List<ItalicSpan> named = LABEL_PATTERNS.contains(match.getRule().getFullId())
            ? Stream.concat(labels(naming, Language.POLISH).stream(), titles.stream()).toList()
            : titles;
        List<AnalyzedTokenReadings> predicates = PatternTokens.of(match).stream()
            .filter(token -> token.hasPosTag(PREDICATIVE) || token.hasPosTagStartingWith("verb:"))
            .filter(token -> !token.hasPosTagStartingWith("verb:inf")).toList();
        return predicates.size() == 2
            && predicates.stream().filter(token -> inside(naming, match, named, token)).count() == 1;
    }

    private static boolean inside(
        ReferenceNaming naming, RuleMatch match, Collection<ItalicSpan> labels, AnalyzedTokenReadings token
    ) {
        int offset = match.getFromPos() - match.getFromPosSentence();
        int from = naming.at(offset + token.getStartPos());
        int until = naming.past(offset + token.getEndPos());
        return labels.stream().anyMatch(span -> span.contains(from, until));
    }
}
