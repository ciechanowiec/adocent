package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.document.AnchorText;
import eu.ciechanowiec.adocent.document.ReferenceNaming;
import eu.ciechanowiec.adocent.document.SpanText;
import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.languagetool.TechnicalLiterals.Spelled;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * One document checked against every LanguageTool rule of its language.
 *
 * <p>The check runs sentence by sentence rather than over the whole document at once. A sentence is
 * the largest piece of prose whose place in the sources adocent knows, so checking one at a time is
 * what lets a finding point at the line it belongs to instead of at the top of the file.
 *
 * <p>A sentence is given to the engine as a reader reads it, and the author-written wording view
 * decides afterwards which of the matches to keep. Both halves of that are needed. These rules judge
 * the author's own wording, so the specification has them leave out comments, attributes, macros and
 * everything shown in monospaced type, and a match landing on any of those objects to markup nobody
 * wrote as wording. Handing the engine the masked view instead would leave the blanks where those
 * words stood, and a grammar checker reads a hole where a noun belongs as a fault of the sentence
 * around it, so masking the input trades findings about markup for findings about the gaps left by
 * removing it. Reading the sentence nearly whole and dropping what lands on markup answers both.
 *
 * <p>What is taken out before the engine reads is the naming of a cross-reference and of a link,
 * because a reader is shown the words in the brackets and never the address before them, and the
 * marks of formatting, because a reader is shown the slant of italic words or the line under an
 * underlined phrase and never the underscores, roles and hashes they are written with. The marks are
 * read over the whole paragraph, since italics may open in one of its sentences and close in another.
 * A character reference is read as the character it codes, a link showing no words as its address,
 * and a letter written with a separate accent as the one composed letter it renders as. A spelling
 * objection to a word written with raised or lowered characters, such as a formula, is dropped. A rule weighing the
 * article in
 * front of such a reference weighs it against the word the
 * naming opens with unless the naming is gone, and the engine reads a word with a mark glued to it as
 * a word it does not know. Both are taken out rather than blanked, since a run of spaces where
 * characters stood is itself something the engine objects to, and each match is carried back onto the
 * sentence as written before anything reads it.
 *
 * <p>A reference showing no words of its own is not taken out but read as the words the place it
 * names supplies, because that is what a reader is shown of it. A section supplies its heading, which
 * is a title rather than a phrase of the sentence, so a reference to one is read as a single name
 * instead of the heading's words: a heading that is a clause would otherwise read as a clause the
 * sentence joins without a comma. A fault lying wholly inside those
 * words is the fault of the place that supplies them, and it is raised there, where the author wrote
 * them and would have to edit them. Raising it at every reference besides would report one fault as
 * many. A fault reaching out of those words into the sentence around them belongs to the reference
 * that brought them in, and it is raised over the whole of that reference.
 *
 * <p>The headings that open the sections are read as well as the paragraphs of the body, because a
 * heading is prose an author wrote and a reader reads. So is the reference text an anchor declares,
 * which renders nowhere near the anchor itself but at every cross-reference showing none of its own,
 * and is therefore read apart from the sentence the anchor is written in rather than inside it.
 *
 * <p>A sentence written on the line of a list item or in a table cell, a heading, a native block title,
 * and the reference
 * text of an anchor are each read for their wording like any other, and only the rules about the shape of a sentence
 * are held back
 * from them. Such a sentence continues the wording around it rather than standing on its own: it
 * opens lowercase, it ends without a period as readily as not, and it leans on the wording beside it
 * for a subject it never states. The specification has those rules leave it alone. A paragraph
 * attached below the line of a list item stands on its own, so every rule reads it.
 *
 * <p>Paired brackets and quotation marks are the exception to the sentence-sized reading. A pair
 * may surround several sentences, so the two LanguageTool rules judging those marks are kept only
 * when the complete paragraph, heading, or label leaves the punctuation unpaired. The engine still
 * reads one sentence at a time, which preserves the exact source location of a genuine finding.
 *
 * <p>The closing parenthesis of a Polish point reference such as {@code lit. f)} has no mate, and a
 * Polish alternative ending such as {@code (-aś)} is left to the convention check that objects to it,
 * so neither is objected to here. Both are described by {@link PolishNotation}.
 *
 * <p>The single-word spellings the vocabulary accepts in a written case, and the acronyms this
 * document expands, are told to the engine before it reads, because the spelling rule writes out
 * its suggestions for every word it does not know, which is the greater part of what checking a
 * sentence costs, and an engine told those words writes out none for them. An engine told the words
 * of one document is lent to no document that accepts other words. Everything else the vocabulary
 * accepts, an all-lowercase spelling and a multiword name, is applied after the engine reads the
 * sentence, on the finding, where the exact comparison is made, and a finding dropped there reaches
 * nothing but the document it was raised about. The reviewed lexical replacements share these
 * spelling protections. Other rules retain their independent scope. A spelling objection to a word
 * the other language's dictionary accepts asks for a language mark instead, as {@link
 * UnmarkedLanguage} describes. An acronym and a unit symbol after a number are no misspelling, as
 * {@link AcronymWord} and {@link UnitSymbol} describe, nor is a classification code such as
 * {@code B05.0}, as {@link ClassificationCode} describes, and neither is a Polish prefix standing for the
 * ending of the next compound, as {@link SuspendedPrefix} describes. A misspelling inside a quotation in AsciiDoc
 * quotation marks is the author's and is kept, unless a source the document cites holds the
 * quotation exactly. The spelling objections inside a file name, a path, an option or an identifier
 * written as prose are reported once, over the whole name, with the advice to set it in monospace,
 * as {@link TechnicalLiterals} describes.
 *
 * <p>The stretches of prose are read side by side, each with an engine lent for the length of it,
 * because an engine reads one sentence at a time and a document has as many sentences as it has.
 * Every engine reads a sentence the same way, and the findings are handed back in the order the
 * sentences are written, so what is raised is the same however many threads read. One engine is
 * warmed before the rest are lent, so that the language is loaded once rather than by every engine
 * the threads start at the same moment.
 *
 * @param parsed     the parsed document to check
 * @param vocabulary the spellings the document's spelling rule accepts
 */
public record LanguageToolCheck(ParsedDocument parsed, Vocabulary vocabulary) {

    private static final String OPENED = "<suggestion>";

    private static final String CLOSED = "</suggestion>";

    private static final String QUOTED = "\"";

    private static final Pattern WRITTEN_TERM = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}'-]*");

    /*
     * The rules of the embedded LanguageTool version that read a text for the shape of a whole
     * sentence: how one opens, how one ends, and the subject one states. A fragment has none of the
     * three on its own account, so a rule of this kind answers about something the fragment never
     * set out to be. They are named as LanguageTool declares them, because the LanguageTool group
     * is the one group whose names adocent does not give.
     */
    private static final Set<String> SENTENCE_SHAPE = Set.of(
        "AGREEMENT_SENT_START", "ARTICLE_MISSING", "HE_VERB_AGR", "MASS_AGREEMENT", "PUNCTUATION_PARAGRAPH_END",
        "PUNCTUATION_PARAGRAPH_END2", "UPPERCASE_SENTENCE_START"
    );

    /**
     * Runs the rules over the document.
     *
     * @return the findings the rules raised, in the order the sentences are written
     * @throws FailedRunException when the engine cannot read a sentence
     */
    public List<LanguageToolFinding> raised() {
        AcronymExpansions expansions = AcronymExpansions.of(this.parsed());
        Checking checking = new Checking(
            new LanguageToolCatalog(this.parsed().document().language()),
            new SentenceReadings(
                new SpanText(this.parsed().document().source()),
                WordedSpan.withoutQuotations(this.parsed()),
                WordedSpan.quoting(this.parsed()),
                AnchorText.of(this.parsed().document(), SectionName.NAME)
            ),
            expansions,
            IgnoredSpellings.of(this.parsed().document().language(), this.vocabulary(), expansions)
        );
        LanguageToolEngines.warmed(checking.ignored());
        return this.checked()
            .toList()
            .parallelStream()
            .flatMap(prose -> this.raised(checking, prose).stream())
            .toList();
    }

    /*
     * The prose is what says whether a sentence stands on its own, and the sentences of one stretch
     * are checked together, with one lent engine, so that the answer is reached once for all of them.
     */
    private List<LanguageToolFinding> raised(Checking checking, CheckedProse prose) {
        Checking scoped = new Checking(
            checking.catalog(), prose.location().map(checking.readings()::within).orElse(checking.readings()),
            checking.expansions(), checking.ignored()
        );
        PairedPunctuation punctuation = PairedPunctuation.of(
            prose, scoped.readings(), this.parsed().document().language()
        );
        return LanguageToolEngines.with(scoped.ignored(), engine -> this.raised(engine, scoped, prose))
            .stream()
            .filter(punctuation::keeps)
            .filter(raised -> prose.standing() || !SENTENCE_SHAPE.contains(raised.rule().name()))
            .toList();
    }

    /*
     * Everything read off a match is read while the engine is lent, because a match names the rule
     * of the engine that raised it, and the spelling rule is asked about a word through that rule.
     */
    private List<LanguageToolFinding> raised(JLanguageTool engine, Checking checking, CheckedProse prose) {
        List<ReferenceNaming> namings = checking.readings().namings(prose);
        return IntStream.range(0, namings.size())
            .mapToObj(at -> new ReadSentence(prose.sentences().get(at), namings.get(at)))
            .flatMap(read -> this.raised(engine, checking, read, prose.standing()).stream())
            .toList();
    }

    private List<LanguageToolFinding> raised(
        JLanguageTool engine, Checking checking, ReadSentence read, boolean standing
    ) {
        Sentence sentence = read.sentence();
        ReferenceNaming naming = read.naming();
        String written = checking.readings().written(sentence);
        String worded = checking.readings().worded(sentence);
        String quoted = checking.readings().quoted(sentence);
        PolishNotation notation = PolishNotation.of(naming.shown(), this.parsed().document().language());
        TechnicalTokens technical = new TechnicalTokens(naming.shown());
        Stream<RuleMatch> authored = EngineQueries.matched(engine, sentence, technical.shown()).stream()
            .filter(technical::keeps)
            .filter(notation::keeps)
            .filter(match -> SectionName.keeps(naming.shown(), match))
            .filter(match -> UnitSymbol.keeps(naming.shown(), match))
            .filter(match -> SuspendedPrefix.keeps(naming.shown(), match))
            .filter(match -> AuthorApostrophes.keeps(worded, match));
        TechnicalLiterals literals = new TechnicalLiterals(written);
        List<RuleMatch> kept = grammatical(authored, standing)
            .filter(match -> !naming.inserted(match.getFromPos(), match.getToPos()))
            .filter(match -> MarkedControlLabel.keeps(naming, match))
            .map(match -> located(match, naming))
            .filter(literals::keeps)
            .filter(match -> MarkedPunctuation.keeps(written, match))
            .filter(match -> RaisedWord.keeps(written, match))
            .filter(match -> AcronymWord.keeps(written, match))
            .filter(match -> ClassificationCode.keeps(written, match))
            .filter(match -> AcceptedNamePhrase.keeps(worded, this.vocabulary(), match))
            .filter(match -> FixedCaseName.keeps(worded, this.vocabulary(), match))
            .filter(match -> AcronymNameSpelling.keeps(worded, this.vocabulary(), match))
            .filter(match -> objecting(judged(worded, quoted, match), match))
            .filter(match -> this.objected(written, judged(worded, quoted, match), checking.expansions(), match))
            .map(technical::restored)
            .toList();
        return literals.spelled(kept).stream()
            .flatMap(spelled -> declared(checking, sentence, judged(worded, quoted, spelled.match()), spelled).stream())
            .toList();
    }

    private static Optional<LanguageToolFinding> declared(
        Checking checking, Sentence sentence, String worded, Spelled spelled
    ) {
        RuleMatch match = spelled.match();
        return checking.catalog().rule(new ReplacementProjection(match.getRule().getId()).declaredId())
            .map(
                rule -> new LanguageToolFinding(
                    rule.id(), spelled.said()
                        .map(said -> new Finding(span(sentence, match), said, Optional.empty()))
                        .orElseGet(() -> finding(sentence, worded, match))
                )
            );
    }

    /*
     * The spelling rule judges a word wherever the author chose it, so it decides by the wording
     * with the author's own quotations kept. Every other rule keeps to the wording view, which
     * leaves a quotation out of the grammar of the sentence around it.
     */
    private static String judged(String worded, String quoted, RuleMatch match) {
        return match.getRule() instanceof SpellingCheckRule ? quoted : worded;
    }

    /*
     * Grammar filters share the upstream sentence coordinates. Source-wording filters run after
     * these matches are carried back onto the author's markup.
     */
    private static Stream<RuleMatch> grammatical(Stream<RuleMatch> matches, boolean standing) {
        return laterGrammatical(earlierGrammatical(matches), standing);
    }

    /*
     * The filters are split alphabetically only to keep each chain readable.
     */
    private static Stream<RuleMatch> earlierGrammatical(Stream<RuleMatch> matches) {
        return matches
            .filter(ApplicationCollocation::keeps)
            .filter(AttributiveParticiple::keeps)
            .filter(BareParticiple::keeps)
            .filter(CallableNoun::keeps)
            .filter(ClassificationObject::keeps)
            .filter(ClausalNegation::keeps)
            .filter(CodeBoundaryRepetition::keeps)
            .filter(CodeModifiedNoun::keeps)
            .filter(CompoundCardinal::keeps)
            .filter(CompoundSubject::keeps)
            .filter(CoordinatedGenitiveNumber::keeps)
            .filter(CoordinatedNounModifiers::keeps)
            .filter(CoordinatedSeries::keeps)
            .filter(DatedRange::keeps)
            .filter(DeterminedParticiple::keeps)
            .filter(GenitiveModifier::keeps)
            .filter(GerundObject::keeps)
            .filter(GroupedGenitiveNumber::keeps)
            .filter(HyphenatedSubject::keeps)
            .filter(IdentifyingNumber::keeps)
            .filter(IncubationPeriod::keeps)
            .filter(InsertedDesignation::keeps)
            .filter(InstrumentalPhrase::keeps)
            .filter(IntroducedConjunction::keeps)
            .filter(LaterNounPhrase::keeps)
            .filter(MainClause::keeps);
    }

    private static Stream<RuleMatch> laterGrammatical(Stream<RuleMatch> matches, boolean standing) {
        return matches
            .filter(ModalInversion::keeps)
            .filter(ModifiedOther::keeps)
            .filter(NamedEnumeration::keeps)
            .filter(NominalEnd::keeps)
            .filter(match -> NominalHead.keeps(match, standing))
            .filter(NumberedStage::keeps)
            .filter(ParallelQuestion::keeps)
            .filter(PluralSubject::keeps)
            .filter(PolishAgreement::keeps)
            .filter(PossessiveIts::keeps)
            .filter(PossessiveNoun::keeps)
            .filter(PostposedModifier::keeps)
            .filter(PrepositionalRelative::keeps)
            .filter(PrepositionalTo::keeps)
            .filter(PurposeComparison::keeps)
            .filter(RangedCause::keeps)
            .filter(RelativeAttachment::keeps)
            .filter(RelativeOne::keeps)
            .filter(SeparateAlternatives::keeps)
            .filter(SeparateNegation::keeps)
            .filter(SeparatePairs::keeps)
            .filter(SingularSubjectVerb::keeps)
            .filter(TerminalPlural::keeps);
    }

    /*
     * The paragraphs are read before the headings and the labels only because one has to be read
     * first.
     * A finding is placed by the span it carries and the run sorts the findings by that span, so the
     * order the two are walked in reaches nothing that is reported.
     */
    private Stream<CheckedProse> checked() {
        Stream<CheckedProse> paragraphs = this.parsed().document().body().paragraphs().stream().map(
            CheckedProse::of
        );
        Stream<CheckedProse> headings = this.parsed().document().sections().stream().map(CheckedProse::of);
        Stream<CheckedProse> labels = this.parsed().document()
            .markup()
            .anchors()
            .stream()
            .flatMap(anchor -> anchor.referenceText().map(text -> CheckedProse.of(anchor, text)).stream());
        return Stream.concat(paragraphs, Stream.concat(headings, labels));
    }

    /*
     * The engine reads the sentence a reader is shown, so a match it raises is measured from words
     * some of which the author wrote elsewhere. Carrying the match back onto the sentence as written
     * puts it where the author wrote it, which is what every reading after this one, and the finding
     * itself, is measured in. A match reaching into words a reference stands for carries back over
     * the whole of that reference, which is the text an author would edit to answer it.
     */
    private static RuleMatch located(RuleMatch match, ReferenceNaming naming) {
        match.setOffsetPosition(naming.at(match.getFromPos()), naming.past(match.getToPos()));
        return match;
    }

    /*
     * A match objects to the author's wording only where the wording view still holds something at
     * the place it landed on. The two readings are the same length, so the offsets of the match
     * address the same characters in both, and a stretch the view has blanked away is a stretch the
     * author wrote as markup rather than as wording.
     */
    private static boolean objecting(String worded, RuleMatch match) {
        return !covered(worded, match).isBlank();
    }

    /*
     * The reviewed lexical replacements share the spelling rule's vocabulary and acronym
     * protections even though upstream emits them as SpecificIdRule rather than SpellingCheckRule.
     * Other grammar, capitalization and repetition findings retain their independent scope.
     */
    private boolean objected(
        String written, String worded, AcronymExpansions expansions, RuleMatch match
    ) {
        if (new ReplacementProjection(match.getRule().getId()).selected()) {
            return this.vocabulary().outsideSpelling(worded, match.getFromPos(), match.getToPos())
                && this.unaccepted(covered(worded, match), expansions);
        }
        return !(match.getRule() instanceof SpellingCheckRule)
            || this.spellingObjected(written, worded, expansions, match);
    }

    private boolean spellingObjected(
        String written, String worded, AcronymExpansions expansions, RuleMatch match
    ) {
        return this.vocabulary().outsideSpelling(worded, match.getFromPos(), match.getToPos())
            && this.ordinarySpellingObjected(written, worded, expansions, match);
    }

    private boolean ordinarySpellingObjected(
        String written, String worded, AcronymExpansions expansions, RuleMatch match
    ) {
        SpellingCheckRule spelling = (SpellingCheckRule) match.getRule();
        String term = covered(written, match);
        String authored = covered(worded, match);
        if (term.equals(authored)) {
            return this.unaccepted(term, expansions);
        }
        return WRITTEN_TERM.matcher(authored)
            .results()
            .map(MatchResult::group)
            .anyMatch(found -> this.unaccepted(found, expansions) && EngineQueries.misspelled(spelling, found));
    }

    private boolean unaccepted(String term, AcronymExpansions expansions) {
        return !this.vocabulary().accepts(term) && !expansions.contains(term);
    }

    private static String covered(String written, RuleMatch match) {
        return written.substring(
            Math.min(match.getFromPos(), written.length()), Math.min(match.getToPos(), written.length())
        );
    }

    private static Finding finding(Sentence sentence, String worded, RuleMatch match) {
        String before = worded.substring(0, Math.min(match.getFromPos(), worded.length()));
        return UnmarkedLanguage.message(before, covered(worded, match).strip(), match)
            .map(said -> new Finding(span(sentence, match), said, Optional.empty()))
            .orElseGet(
                () -> new Finding(
                    span(sentence, match),
                    message(match).replace(OPENED, QUOTED).replace(CLOSED, QUOTED),
                    match.getSuggestedReplacements().stream().findFirst()
                )
            );
    }

    private static String message(RuleMatch match) {
        return "OXFORD_NEW_CLAUSE[1]".equals(match.getRule().getFullId())
            ? "Consider adding a comma before 'and' to separate the completed list from the following clause,"
                + " which has its own subject and verb."
            : match.getMessage();
    }

    /*
     * A match is placed by an offset into the sentence as written, whose line breaks are folded to
     * single spaces. Folding keeps every column of the line it folded, so the offset is a column
     * wherever no fold stands before it, which is what the guard tests: one line, and an end that
     * still falls inside the sentence. Anywhere else the whole sentence is the narrowest place the
     * finding can honestly be put.
     */
    private static SourceSpan span(Sentence sentence, RuleMatch match) {
        SourceSpan whole = sentence.span();
        int ended = whole.startColumn() + match.getToPos() - 1;
        return whole.startLine() == whole.endLine() && ended <= whole.endColumn()
            ? new SourceSpan(
                whole.path(), whole.startLine(),
                whole.startColumn() + match.getFromPos(), whole.endLine(), ended
            )
            : whole;
    }

    /*
     * One sentence together with the reading of it a reader is shown, which is read over the whole
     * prose the sentence stands in.
     */
    private record ReadSentence(Sentence sentence, ReferenceNaming naming) {
    }

    private record Checking(
        LanguageToolCatalog catalog,
        SentenceReadings readings,
        AcronymExpansions expansions,
        IgnoredSpellings ignored
    ) {
    }
}
