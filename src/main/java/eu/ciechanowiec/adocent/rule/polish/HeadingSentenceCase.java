package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.HeadingCase;
import eu.ciechanowiec.adocent.rule.wording.HeadingTitle;
import eu.ciechanowiec.adocent.rule.wording.SentenceCase;
import eu.ciechanowiec.adocent.rule.wording.WordedHeading;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.stream.Stream;

/**
 * Objects to a Polish heading written outside sentence case.
 *
 * <p>Polish capitalizes a title the way it capitalizes a sentence: the first word and the proper
 * names, and nothing else. A heading carried over from English title case capitalizes every word of
 * itself, which reads to a Polish reader as a string of names rather than as a phrase.
 *
 * <p>A capital after the actual initial word is rejected when the dictionary reads the word, in
 * lowercase, as an ordinary word, even where it also knows a name spelled the same way, as it knows
 * {@code Reguły}. A word the dictionary knows only as a name, a spelling the document's prose
 * capitalizes by choice, a word beside either of those, an unknown word and an exact declared name
 * keep their own case.
 *
 * <p>Polish declines its names, so a heading often writes a name in another form than the prose:
 * {@code Wulkany poza Ziemią} after {@code wokół Ziemi}. A word sharing its first four
 * letters with a single word the prose capitalizes by choice or the vocabulary declares keeps its
 * capital as well. A heading of several questions or exclamations opens each of them with a capital,
 * so the first word after a question mark or an exclamation mark may keep its capital too. So may the
 * word directly after an opening quotation mark, which opens a quoted name, as {@code Rodzina} does in
 * {@code Kto może skorzystać z programu "Rodzina 800+"}.
 *
 * <p>A number typed before the title, as in {@code 2.1. Uwierzytelnianie tokenem}, is not its first
 * word, so the word after it is.
 *
 * <p>An established act name after a statutory unit, as {@code Konstytucji} in
 * {@code Art. 30 Konstytucji a wolność słowa}, keeps the capital that the legal reference rule requires
 * of it.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
record HeadingSentenceCase(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return PolishChecks.rule("HeadingSentenceCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SentenceCase sentence = SentenceCase.declined(parsed, this.vocabulary());
        DefinedTerms defined = DefinedTerms.of(parsed);
        return new Wording(parsed).headings().stream()
            .filter(heading -> !this.sentenced(heading, sentence, defined))
            .map(heading -> at(heading, parsed.document().language()))
            .toList();
    }

    /*
     * A heading whose words say nothing about its case is left alone, which is what an empty list of
     * ordinary words yields here: the first word settles nothing and nothing follows it to count.
     */
    private boolean sentenced(WordedHeading heading, SentenceCase sentence, DefinedTerms defined) {
        HeadingTitle title = HeadingTitle.of(heading);
        HeadingCase casing = new HeadingCase(
            EstablishedNames.masked(defined.masked(title.wording())), List.of(), this.vocabulary()
        );
        List<Integer> reopened = Stream.concat(casing.reopenedIndices().stream(), casing.quotedIndices().stream())
            .toList();
        List<Integer> later = casing.laterIndices(title.written()).stream()
            .filter(index -> !reopened.contains(index))
            .toList();
        return casing.opening(title.written()).map(HeadingCase::capitalized).orElse(true)
            && sentence.lowered(casing, later);
    }

    private static Finding at(WordedHeading heading, Language language) {
        return heading.found(
            WordingCatalog.carried().formatted(PolishMessage.HEADING_CASE, language, heading.wording().strip())
        );
    }
}
