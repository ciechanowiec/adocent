package eu.ciechanowiec.adocent.rule.prose.reading;

import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.QuotationWording.QuotedReading;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.citation.CitedFootnote;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.WordedSentence;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The ordinary footnotes of one document, each read on its own as a paragraph of body prose is read.
 *
 * <p>The body readings blank every footnote, because a footnote is not part of the sentence its
 * marker stands in. An ordinary footnote is still wording its author wrote, so a rule that reads it
 * reads it here, apart from the body and from every other footnote, with the protections of the body
 * kept: code, quotations a cited source holds, inline language spans and the titles of cited works.
 * A footnote that opens with a reference to a source record takes its wording from that record, a
 * reuse adds no wording, and a footnote inside a quote block is someone else's, so none of them is
 * read.
 *
 * <p>Every reading keeps the columns the footnote was written at, so a finding names its place in the
 * sources and a suppression of that line applies to it.
 *
 * @param parsed the document whose footnotes are read
 */
public record NoteProse(ParsedDocument parsed) {

    private static final char BLANK = ' ';

    /**
     * Gives the lines each ordinary footnote is written on, every line masked down to that footnote.
     *
     * @return one line for each source line of each footnote, in the order the footnotes are written
     */
    List<ProseLine> lines() {
        NoteOffsets located = this.located();
        NoteWording wording = this.noteWording();
        return this.ordinary(located).stream().flatMap(
            note -> located.lines(
                note.bodyStart(), wording.of(note, QuotedReading.PUNCTUATED), wording.of(note, QuotedReading.OPENED)
            )
        ).toList();
    }

    /**
     * Gives every sentence of each ordinary footnote beside the wording its author wrote in it.
     *
     * @return the sentences, in the order the footnotes are written
     */
    public List<WordedSentence> sentences() {
        NoteOffsets located = this.located();
        NoteWording wording = this.noteWording();
        return this.ordinary(located).stream().flatMap(
            note -> AuthoredSentence.worded(
                located.fragment(note), wording.of(note, QuotedReading.PUNCTUATED),
                wording.of(note, QuotedReading.MUTED), this.parsed().document().language()
            ).stream()
        ).toList();
    }

    private NoteOffsets located() {
        return new NoteOffsets(this.parsed().document().source());
    }

    private List<CitedFootnote> ordinary(NoteOffsets located) {
        Set<Integer> quoted = new QuotationLines(located.source()).lines();
        return new CitationReading(this.parsed()).footnotes().stream()
            .filter(note -> !note.citation() && !note.reuse())
            .filter(note -> !quoted.contains(located.index(note.bodyStart()) + 1))
            .toList();
    }

    private NoteWording noteWording() {
        return new NoteWording(new AuthorWording(this.parsed()), new AuthoredCharacters(this.parsed()));
    }

    /*
     * A footnote body as a rule reads the body prose, with the titles a footnote names kept out.
     */
    private record NoteWording(AuthorWording author, AuthoredCharacters characters) {

        private String of(CitedFootnote note, QuotedReading quotations) {
            return this.characters().note(note.body(), this.author().inline(note.body(), quotations));
        }
    }

    /*
     * The expanded sources with the offset each line starts at in their text joined by line feeds,
     * which is how a footnote locates its body.
     */
    private record NoteOffsets(DocumentSource source, List<Integer> starts) {

        private NoteOffsets(DocumentSource source) {
            this(source, starts(source));
        }

        private Stream<ProseLine> lines(int bodyStart, String wording, String quoting) {
            int first = this.index(bodyStart);
            int last = this.index(bodyStart + wording.length() - 1);
            return IntStream.rangeClosed(first, last).mapToObj(
                index -> new ProseLine(
                    this.source().lines().get(index), this.placed(index, bodyStart, wording),
                    this.placed(index, bodyStart, quoting)
                )
            ).filter(line -> !line.wording().isBlank() || !line.quoting().isBlank());
        }

        /*
         * The footnote's wording is copied over a blank line at the columns it was written at, so
         * the line reads as the footnote alone and never as the body or another footnote beside it.
         */
        private String placed(int index, int bodyStart, String wording) {
            int lineStart = this.starts().get(index);
            char[] shown = new char[this.source().lines().get(index).text().length()];
            Arrays.fill(shown, BLANK);
            int from = Math.max(bodyStart, lineStart);
            int until = Math.min(bodyStart + wording.length(), lineStart + shown.length);
            if (from < until) {
                wording.getChars(from - bodyStart, until - bodyStart, shown, from - lineStart);
            }
            return new String(shown);
        }

        private SourceFragment fragment(CitedFootnote note) {
            int end = note.bodyStart() + note.body().length() - 1;
            int first = this.index(note.bodyStart());
            int last = this.index(end);
            return new SourceFragment(
                this.source(), first + 1, note.bodyStart() - this.starts().get(first) + 1, last - first + 1,
                end - this.starts().get(last) + 1
            );
        }

        private int index(int offset) {
            int found = 0;
            for (int index = 0; index < this.starts().size() && this.starts().get(index) <= offset; index += 1) {
                found = index;
            }
            return found;
        }

        private static List<Integer> starts(DocumentSource source) {
            List<Integer> starts = new ArrayList<>();
            int running = 0;
            for (SourceLine line : source.lines()) {
                starts.add(running);
                running += line.text().length() + 1;
            }
            return List.copyOf(starts);
        }
    }
}
