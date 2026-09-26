package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.FootnoteMarkup;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.rule.DocumentCheck;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects a paragraph written with one sentence on each source line.
 *
 * <p>Writing a sentence per line makes a version-control diff show one changed sentence instead of
 * one changed paragraph, which is exactly why it is tempting. It also makes the source stop looking
 * like the prose it is: the author edits lines rather than paragraphs, and the rhythm of the writing
 * goes with it. This document set writes paragraphs as continuous prose and reads diffs by word.
 */
record OneSentencePerLine() implements DocumentCheck {

    private static final int RUN = 2;

    private static final Pattern ENDING = Pattern.compile("[.?!][\"')\\]_*]*\\s*$");

    @Override
    public RuleId id() {
        return MarkupReading.rule("OneSentencePerLine");
    }

    @Override
    public List<Finding> findings(Document document) {
        return document.body().paragraphs().stream()
            .filter(OneSentencePerLine::separated)
            .map(
                paragraph -> Finding.at(
                    paragraph, "Paragraph writes exactly one sentence on each source line; "
                        + "write continuous prose without a line break for every sentence"
                )
            )
            .toList();
    }

    private static boolean separated(Paragraph paragraph) {
        return paragraph.sentences().size() >= RUN && uniform(paragraph);
    }

    private static boolean uniform(Paragraph paragraph) {
        List<Sentence> sentences = paragraph.sentences();
        return paragraph.span().endLine() - paragraph.span().startLine() + 1 == sentences.size()
            && sentences.stream().allMatch(
                sentence -> sentence.span().path().equals(paragraph.span().path())
                    && singleLine(sentence)
            )
            && sentences.stream().map(sentence -> sentence.span().startLine()).distinct().count() == sentences.size();
    }

    private static boolean singleLine(Sentence sentence) {
        return sentence.span().startLine() == sentence.span().endLine()
            && ENDING.matcher(FootnoteMarkup.blanked(sentence.text())).find();
    }
}
