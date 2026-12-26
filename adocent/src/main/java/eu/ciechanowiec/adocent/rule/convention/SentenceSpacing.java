package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.inline.AnchorText;
import eu.ciechanowiec.adocent.document.prose.TechnicalToken;
import eu.ciechanowiec.adocent.document.wording.ReferenceNaming;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.ConventionMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.JournalReferences;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to two sentences separated by no space at all or by more than one.
 *
 * <p>The letters are matched as lowercase and uppercase letters of any alphabet rather than the
 * twenty-six of the English one. The rule applies to a document in either language, so it has to
 * recognize the end of a sentence written in either alphabet.
 *
 * <p>A period, a question mark or an exclamation mark with no space after it may also be part of one
 * word, such as a name written {@code Cyber.Mil}. A word the project vocabulary declares whole is that
 * name and separates no sentences. So does a period inside a name joined at least twice by periods,
 * underscores, slashes or backslashes, such as {@code Client.Tests.Core}, and the period of an
 * abbreviation such as {@code Dz.U.}, as {@link TechnicalToken} describes.
 *
 * @param vocabulary the project's declared spellings
 */
record SentenceSpacing(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern INVALID
        = Pattern.compile("\\p{Ll}[.?!] {2,}\\p{Lu}|\\p{Ll}[.?!]\\p{Lu}");

    @Override
    public RuleId id() {
        return ConventionChecks.rule("SentenceSpacing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        List<SourceLine> written = document.source().lines();
        List<SourceLine> worded = new JournalSentenceWording(parsed).lines();
        AnchorText anchors = AnchorText.of(document);
        String message = WordingCatalog.carried().text(ConventionMessage.SENTENCE_SPACING, document.language());
        return IntStream.range(0, written.size())
            .mapToObj(index -> new ReadLine(written.get(index), worded.get(index), anchors, this.vocabulary()))
            .flatMap(line -> line.findings(message))
            .toList();
    }

    /**
     * One source line read as a reader sees its references, beside its author-wording view.
     *
     * <p>Reference naming is removed before spacing is judged, so its source length cannot look like
     * a run of spaces to the rule. A match is then carried back to the source and kept only when the
     * author-wording view says it covers prose rather than markup or verbatim content.
     *
     * @param written    the line exactly as the author wrote it
     * @param worded     the line with non-wording blanked out
     * @param anchors    the words supplied by references with no explicit text
     * @param vocabulary the project's declared spellings
     */
    private record ReadLine(SourceLine written, SourceLine worded, AnchorText anchors, Vocabulary vocabulary) {

        private Stream<Finding> findings(String message) {
            ReferenceNaming naming = new ReferenceNaming(this.written().text(), this.anchors());
            String shown = naming.shown();
            JournalReferences journals = new JournalReferences(shown);
            return INVALID.matcher(shown)
                .results()
                .filter(match -> !naming.inserted(match.start(), match.end()))
                .filter(match -> this.objecting(naming, match))
                .filter(match -> this.undeclared(naming, match))
                .filter(match -> !joining(shown, match))
                .filter(match -> !journals.contains(match.start(), match.end()))
                .map(match -> this.found(naming, shown, match, message));
        }

        private boolean objecting(ReferenceNaming naming, MatchResult match) {
            int length = this.worded().text().length();
            int from = Math.min(naming.at(match.start()), length);
            int to = Math.min(naming.past(match.end()), length);
            return !this.worded().text().substring(from, to).isBlank();
        }

        private boolean undeclared(ReferenceNaming naming, MatchResult match) {
            int length = this.written().text().length();
            int from = Math.min(naming.at(match.start()), length);
            int to = Math.min(naming.past(match.end()), length);
            boolean joined = !match.group().contains(" ");
            return !joined || this.vocabulary().outsideSpelling(this.written().text(), from, to);
        }

        /*
         * A period with no space after it inside a name joined at least twice, such as
         * Tests.Core\E2E, or in an abbreviation such as Dz.U., ends no sentence.
         */
        private static boolean joining(String shown, MatchResult match) {
            return !match.group().contains(" ") && TechnicalToken.joining(shown, match.end() - 1);
        }

        private Finding found(ReferenceNaming naming, String shown, MatchResult match, String message) {
            int start = naming.at(match.start()) + 1;
            SourceSpan span = new SourceSpan(
                this.written().path(),
                this.written().number(),
                start,
                this.written().number(),
                Math.max(start, naming.past(match.end()))
            );
            return new Finding(
                span,
                message.formatted(shown.substring(match.start(), match.end())),
                Optional.empty()
            );
        }
    }
}
