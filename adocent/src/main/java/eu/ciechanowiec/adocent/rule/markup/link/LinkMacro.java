package eu.ciechanowiec.adocent.rule.markup.link;

import eu.ciechanowiec.adocent.document.inline.LinkWording;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One link written in a run of prose.
 *
 * <p>AsciiDoc writes a link either as an explicit macro or as an address carrying bracketed text,
 * and both forms are read the same way here. The text is recovered from the run as written rather
 * than from the masked view the macro was found in, because link text may itself hold a monospaced
 * span and the masked view has blanked it. The text may wrap onto later lines of the run, as it may
 * in the paragraph Asciidoctor renders. The text may hold a bracketed role, as in
 * {@code [.abbr]#Acas#}, and the link closes at the bracket after it rather than at the role's own.
 *
 * @param run   the run the link is written in
 * @param macro the match of the link over the masked view of that run
 */
record LinkMacro(ProseRun run, MatchResult macro) {

    static final Pattern LINK = Pattern.compile(
        "(?:link:[^\\[\\]\\s]+|(?:https?|ftp|irc|file)://[^\\[\\]\\s]+)\\[("
            + LinkWording.ELEMENT + "*+)]"
    );

    private static final Pattern NAVIGATED = Pattern.compile("(?:https?|ftp|irc|file)://.*");

    private static final Pattern SCHEME = Pattern.compile("[A-Za-z][A-Za-z0-9+.\\-]*:.*");

    private static final Pattern MARKS = Pattern.compile("[_*#]");

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final Pattern NAME = Pattern.compile("(?U)\\s*\\w[\\w\\-]*\\s*=.*", Pattern.DOTALL);

    private static final Pattern BLANK_WINDOW = Pattern.compile(
        "(?:^|,)\\s*window\\s*=\\s*(?:_blank|\"_blank\")\\s*(?:,|$)"
    );

    private static final String CARET = "^";

    private static final String MACRO = "link:";

    private static final String FRAGMENT = "#";

    private static final List<String> PASSTHROUGHS = List.of("+++", "++", "+");

    private static final String REFERENCE = "{";

    private static final String NAMED = "=";

    private static final String QUOTE = "\"";

    private static final char OPENING = '[';

    private static final char SEPARATOR = ',';

    /**
     * Finds every link written in one run.
     *
     * @param run the run to read
     * @return the links, in the order the run writes them
     */
    static List<LinkMacro> in(ProseRun run) {
        return LINK.matcher(run.masked())
            .results()
            .map(macro -> new LinkMacro(run, macro))
            .toList();
    }

    /**
     * Gives the link text exactly as the run writes it.
     *
     * @return the text between the brackets, caret, attributes, spaces and line breaks included
     */
    String written() {
        return this.run().written().substring(this.macro().start(1), this.macro().end(1));
    }

    /**
     * Gives the link text as a reader sees it.
     *
     * <p>Named attributes after the text, the caret, the emphasis marks and the line breaks are
     * markup, so they are taken out.
     *
     * @return the displayed text, with each stretch of white space read as one space
     */
    String shown() {
        return SPACES.matcher(MARKS.matcher(this.uncareted()).replaceAll("")).replaceAll(" ").strip();
    }

    /**
     * Says whether the link has no text, so that Asciidoctor displays its address instead.
     *
     * @return whether the text, without the caret, is empty
     */
    boolean empty() {
        return this.uncareted().isEmpty();
    }

    /**
     * Says whether the link requests a separate browsing context.
     *
     * <p>The caret closing the text is the request the guideline writes. The named attribute
     * {@code window=_blank} renders the same {@code target="_blank"}, so it makes the same request.
     * Another window name, such as {@code _self}, renders a target that stays in place and requests
     * nothing separate.
     *
     * @return whether the text, before any named attribute, ends in a caret, or the link names the
     *         {@code _blank} window
     */
    boolean newTab() {
        return this.text().endsWith(CARET) || BLANK_WINDOW.matcher(this.written()).find();
    }

    /*
     * A link leads away from the document unless its target is a fragment of the document itself.
     * A relative target names another document and leads away as surely as an address does. A target
     * opening with an attribute reference, and a scheme a browser does not navigate to, such as a
     * mail address, are left unassessed: the first is known only after substitution, and the second
     * need not leave the document at all.
     */
    boolean outbound() {
        String target = this.target();
        boolean unassessed = target.startsWith(FRAGMENT) || target.startsWith(REFERENCE)
            || SCHEME.matcher(target).matches();
        return NAVIGATED.matcher(target).matches() || !unassessed;
    }

    /**
     * Gives where the link starts.
     *
     * @return the span of the first character of the link
     */
    SourceSpan start() {
        return this.run().at(this.macro().start());
    }

    /*
     * Asciidoctor reads the bracketed text as an attribute list only when it holds an equals sign,
     * and then displays the first positional attribute alone. A first entry that is itself a named
     * attribute leaves no text to display. An equals sign after words that cannot name an attribute is
     * text.
     */
    private String text() {
        String written = this.written();
        return written.contains(NAMED) ? positional(written) : written;
    }

    private static String positional(String written) {
        int quoted = written.startsWith(QUOTE) ? written.indexOf(QUOTE, 1) : -1;
        if (quoted > 0) {
            return written.substring(1, quoted);
        }
        int separator = written.indexOf(SEPARATOR);
        String first = separator < 0 ? written : written.substring(0, separator);
        return NAME.matcher(first).matches() ? "" : first;
    }

    private String uncareted() {
        String text = this.text();
        while (text.endsWith(CARET)) {
            text = text.substring(0, text.length() - CARET.length());
        }
        return text;
    }

    /*
     * A macro target may be written inside an inline passthrough, as in link:++#notes++[notes], so
     * that its characters reach the output untouched. The passthrough marks are not part of the
     * target the reader follows.
     */
    private String target() {
        String whole = this.macro().group();
        String named = whole.substring(0, whole.indexOf(OPENING));
        return named.startsWith(MACRO) ? unpassed(named.substring(MACRO.length())) : named;
    }

    private static String unpassed(String target) {
        for (String mark : PASSTHROUGHS) {
            boolean wrapped = target.length() > 2 * mark.length() && target.startsWith(mark)
                && target.endsWith(mark);
            if (wrapped) {
                return target.substring(mark.length(), target.length() - mark.length());
            }
        }
        return target;
    }
}
