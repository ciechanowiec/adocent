package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.prose.ClauseShape;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.LinePlace;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Bounded forward-reference wording before positively identified numbered explanations.
 *
 * @param vocabulary names whose exact wording belongs to their owner
 */
record NumberedProseIntroduction(Vocabulary vocabulary) implements BuiltInCheck {

    private static final int MINIMUM_ITEMS = 2;

    private static final Pattern END = Pattern.compile("[.!?][\"')\\]_*]*\\s*$");

    @Override
    public RuleId id() {
        return StructureReading.rule("NumberedProseIntroduction");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ListWording wording = new ListWording(parsed);
        ClauseShape shape = new ClauseShape(parsed.document().language());
        ExplanatoryClause clause = new ExplanatoryClause(parsed.document().language());
        ForwardIntroduction phrase = new ForwardIntroduction(parsed.document().language(), this.vocabulary());
        String message = WordingCatalog.carried()
            .text(StructureProseMessage.FORWARD_INTRODUCTION, parsed.document().language());
        return new ListRuns(parsed).all().stream().filter(group -> eligible(group, wording, shape, clause))
            .flatMap(group -> group.introduction().stream())
            .filter(introduction -> END.matcher(wording.of(introduction)).find())
            .filter(introduction -> phrase.matches(IntroductionWording.of(introduction, parsed)))
            .map(introduction -> Finding.at(introduction, message)).distinct().toList();
    }

    private static boolean eligible(
        ListGroup group, ListWording wording, ClauseShape shape, ExplanatoryClause clause
    ) {
        boolean placed = group.ordered() && group.introductionAdjacent() && group.items().size() >= MINIMUM_ITEMS;
        return placed && !GenuineList.candidate(group, wording, shape) && explained(group, wording, clause);
    }

    private static boolean explained(ListGroup group, ListWording wording, ExplanatoryClause clause) {
        boolean definite = group.items().stream().allMatch(member -> explanatory(member, wording, clause));
        boolean corroborated = group.items().stream().anyMatch(member -> extended(member, wording, clause))
            && group.items().stream().allMatch(
                member -> explanatory(member, wording, clause) || corroborated(member, wording, clause)
            );
        return definite || corroborated;
    }

    private static boolean extended(ListMember member, ListWording wording, ExplanatoryClause clause) {
        return explanatory(member, wording, clause) && member.item().header().filter(
            paragraph -> wording.sentences(paragraph) > 1 || continued(paragraph, wording)
        ).isPresent();
    }

    /**
     * Accepts a sibling sentence whose predicate may also read as a noun beside a multi-sentence explanation.
     */
    private static boolean corroborated(ListMember member, ListWording wording, ExplanatoryClause clause) {
        return member.item().header().filter(
            paragraph -> capitalized(wording.of(paragraph)) && END.matcher(wording.of(paragraph)).find()
                && clause.admits(paragraph, wording)
        ).isPresent();
    }

    private static boolean capitalized(String text) {
        return text.codePoints().filter(Character::isLetter).limit(1).anyMatch(Character::isUpperCase);
    }

    private static boolean explanatory(ListMember member, ListWording wording, ExplanatoryClause clause) {
        return member.item().header().filter(
            paragraph -> sentence(paragraph, member, wording, clause) || continued(paragraph, wording)
        ).isPresent();
    }

    private static boolean sentence(
        Paragraph paragraph, ListMember member, ListWording wording, ExplanatoryClause clause
    ) {
        String text = wording.of(paragraph);
        boolean finite = wording.sentences(paragraph) > 1 || clause.matches(paragraph, wording);
        boolean presentation = text.stripTrailing().endsWith(":") && ListWording.introducesBlock(member);
        boolean ending = END.matcher(text).find() || presentation;
        return ending && finite;
    }

    private static boolean continued(Paragraph paragraph, ListWording wording) {
        return paragraph.continuations().stream()
            .filter(continuation -> !wording.quoted().contains(LinePlace.opening(continuation.span())))
            .map(wording::of)
            .anyMatch(value -> END.matcher(value).find() && value.codePoints().anyMatch(Character::isLetter));
    }
}
