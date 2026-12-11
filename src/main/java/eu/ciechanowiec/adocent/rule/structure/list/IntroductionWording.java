package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.prose.SentenceBoundaries;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.regex.Pattern;

/**
 * The last introductory sentence and its protected wording, with equal character positions.
 *
 * @param raw  source wording with ordinary emphasis delimiters blanked
 * @param live the same wording with quotations and non-author content blanked
 */
record IntroductionWording(String raw, String live) {

    private static final Pattern QUOTED = Pattern.compile(
        "\".*?\"|(?<![\\p{L}\\p{M}\\p{N}\\\\])'.*?'(?![\\p{L}\\p{M}\\p{N}])"
            + "|[\\x{201C}\\x{201E}].*?\\x{201D}|\\x{2018}.*?\\x{2019}"
            + "|\\x{00AB}.*?\\x{00BB}|\\x{00BB}.*?\\x{00AB}", Pattern.DOTALL
    );

    private static final Pattern EMPHASIS = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_*\\\\])(__|\\*\\*|_|\\*)(?=\\S)(.+?\\S|\\S)\\1"
            + "(?![\\p{L}\\p{M}\\p{N}_*])", Pattern.DOTALL
    );

    /**
     * Retains only the final sentence of an introduction and the wording the author owns.
     *
     * @param paragraph the introduction selected by the native parser
     * @param parsed    the document that owns the paragraph
     * @return aligned raw and eligible wording
     */
    static IntroductionWording of(Paragraph paragraph, ParsedDocument parsed) {
        String raw = unmarked(paragraph.text());
        String wording = new AuthorWording(parsed).inline(FootnoteMarkup.blanked(paragraph.text()));
        String live = unmarked(QUOTED.matcher(wording).replaceAll(match -> " ".repeat(match.group().length())));
        String last = SentenceBoundaries.in(live.stripTrailing(), parsed.document().language()).stream()
            .reduce((_, sentence) -> sentence)
            .orElse("");
        int start = live.lastIndexOf(last);
        return new IntroductionWording(raw.substring(start), live.substring(start));
    }

    /**
     * Requires the matched phrase to consist entirely of author-written wording.
     *
     * @param start the beginning of the proposed phrase
     * @param end   the exclusive end of the proposed phrase
     * @return whether masking changed none of the phrase's characters
     */
    boolean visible(int start, int end) {
        return this.raw().substring(start, end).equals(this.live().substring(start, end));
    }

    private static String unmarked(String text) {
        StringBuilder result = new StringBuilder(text);
        EMPHASIS.matcher(text).results().forEach(
            match -> {
                int width = match.group(1).length();
                result.replace(match.start(), match.start() + width, " ".repeat(width));
                result.replace(match.end() - width, match.end(), " ".repeat(width));
            }
        );
        return result.toString();
    }
}
