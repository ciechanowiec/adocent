package eu.ciechanowiec.adocent.rule.source.markup;

import eu.ciechanowiec.adocent.document.inline.CharacterReferences;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One page of markup, read for the text the page shows.
 *
 * <p>An archived web source is the page as it stood, scripts and styling included, and neither of
 * those is anything a reader saw, so both are dropped whole rather than stripped of their tags. What
 * is left is the text between the tags, with the references that stand for a character resolved,
 * because an author quoting a page quotes what the page displayed and not how it was encoded.
 *
 * <p>Each kind of markup is dropped in one pass over the page. An element, comment or tag that is
 * opened and never closed is not dropped, and once no closing is left ahead nothing later can close
 * either, so a page cut short or full of unclosed openings is read in time proportional to its length.
 *
 * @param written the page, as text
 */
public record MarkupText(String written) {

    private static final Pattern HIDDEN = Pattern.compile("(?U)<(script|style)\\b", Pattern.CASE_INSENSITIVE);

    private static final Pattern SCRIPT_END = Pattern.compile("</script\\s*>", Pattern.CASE_INSENSITIVE);

    private static final Pattern STYLE_END = Pattern.compile("</style\\s*>", Pattern.CASE_INSENSITIVE);

    private static final Pattern TAG_END = Pattern.compile(">");

    private static final String STYLE = "style";

    private static final int BRACKET = 0;

    private static final int SCRIPT_KIND = 1;

    private static final int STYLE_KIND = 2;

    private static final String SPACE = " ";

    private static final Pattern SUPERSCRIPT = Pattern.compile("<sup(?:\\s[^<>]*)?>", Pattern.CASE_INSENSITIVE);

    private static final Pattern SUPERSCRIPT_END = Pattern.compile("</sup\\s*>", Pattern.CASE_INSENSITIVE);

    private static final Pattern BLOCK = Pattern.compile(
        "(?U)</?(?:p|div|section|article|header|footer|h[1-6]|li|ul|ol|tr|br|hr)\\b[^<>]*>", Pattern.CASE_INSENSITIVE
    );

    /**
     * Reads the text the page shows.
     *
     * @return the visible text, with the markup and the hidden elements gone
     */
    public String visible() {
        String visible = dropped(shown(this.written()), "<!--", "-->");
        String bare = dropped(raised(visible), "<", ">");
        return new CharacterReferences(bare).resolved();
    }

    /**
     * Retains block boundaries as whitespace for statutory headings, without changing quoted wording.
     *
     * @return the visible text with block boundaries preserved
     */
    public String structured() {
        String visible = dropped(shown(this.written()), "<!--", "-->");
        String separated = BLOCK.matcher(raised(visible)).replaceAll("\n");
        return new CharacterReferences(dropped(separated, "<", ">")).resolved();
    }

    private static String raised(String page) {
        StringBuilder marked = new StringBuilder(page.length());
        Matcher opening = SUPERSCRIPT.matcher(page);
        Matcher closing = SUPERSCRIPT_END.matcher(page);
        int copied = 0;
        while (opening.find(copied) && closing.find(opening.end())) {
            String content = dropped(page.substring(opening.end(), closing.start()), "<", ">", "");
            marked.append(page, copied, opening.start()).append('^')
                .append(content).append('^');
            copied = closing.end();
        }
        return marked.append(page, copied, page.length()).toString();
    }

    /*
     * Drops every script and style element, from its opening tag to the first closing tag of the same
     * name after it, whatever the case of either tag.
     */
    private static String shown(String page) {
        StringBuilder shown = new StringBuilder(page.length());
        Matcher opening = HIDDEN.matcher(page);
        Ahead[] ahead = {
            new Ahead(TAG_END.matcher(page)), new Ahead(SCRIPT_END.matcher(page)), new Ahead(STYLE_END.matcher(page))
        };
        int copied = 0;
        int searched = 0;
        while (opening.find(searched)) {
            int end = closed(opening, ahead, page.length());
            if (end < 0) {
                searched = opening.start() + 1;
            } else {
                shown.append(page, copied, opening.start()).append(SPACE);
                copied = end;
                searched = end;
            }
        }
        return shown.append(page, copied, page.length()).toString();
    }

    /*
     * The end of the element that an opening starts, or -1 when nothing closes it. The lookups for the
     * end of the opening tag and for the closing tag of its name move forward to the opening.
     */
    private static int closed(MatchResult opening, Ahead[] ahead, int length) {
        int kind = STYLE.equalsIgnoreCase(opening.group(1)) ? STYLE_KIND : SCRIPT_KIND;
        ahead[BRACKET] = ahead[BRACKET].at(opening.end());
        int content = ahead[BRACKET].found() ? ahead[BRACKET].start() + 1 : length;
        ahead[kind] = ahead[kind].at(content);
        return ahead[kind].found() ? ahead[kind].end() : -1;
    }

    /*
     * Drops every stretch from an opening to the first closing after it. An opening with no closing
     * after it leaves the rest of the page as written, because no later opening has one either.
     */
    private static String dropped(String page, String open, String close) {
        return dropped(page, open, close, SPACE);
    }

    private static String dropped(String page, String open, String close, String replacement) {
        StringBuilder kept = new StringBuilder(page.length());
        int copied = 0;
        int start = page.indexOf(open);
        int end = start < 0 ? -1 : page.indexOf(close, start + open.length());
        while (end >= 0) {
            kept.append(page, copied, start).append(replacement);
            copied = end + close.length();
            start = page.indexOf(open, copied);
            end = start < 0 ? -1 : page.indexOf(close, start + open.length());
        }
        return kept.append(page, copied, page.length()).toString();
    }

    /*
     * The first match at or after a position that only moves forward. It is searched for again only
     * once the position passes the match found before, so every search covers new text, and a search
     * that finds nothing is never repeated, because nothing later can match either.
     */
    private record Ahead(Matcher matcher, int start, int end) {

        private static final int NONE = Integer.MAX_VALUE;

        private static final int UNSEARCHED = -1;

        private Ahead(Matcher matcher) {
            this(matcher, UNSEARCHED, UNSEARCHED);
        }

        private Ahead at(int position) {
            if (this.start() >= position) {
                return this;
            }
            Matcher next = this.matcher();
            return next.find(position) ? new Ahead(next, next.start(), next.end()) : new Ahead(next, NONE, NONE);
        }

        private boolean found() {
            return this.start() != NONE;
        }
    }
}
