package eu.ciechanowiec.adocent.rule.markup.link;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a bare address, and link text that names neither a concept nor a claim.
 *
 * <p>The link text is the name of the concept that the linked page describes or the phrase that the
 * linked source supports, so the sentence keeps its meaning when the markup is stripped from it. A
 * bare address states nothing about what stands at the other end, and neither does a link with
 * empty text, which Asciidoctor displays as its address. A word like "here" states less than
 * nothing: it asks the reader to follow the link to find out what the sentence was saying. The text
 * is compared as a reader sees it, without emphasis marks, the caret or line breaks. The
 * {@code xref} macro is not held to this, because its empty brackets are the correct form and
 * inherit the title of the target.
 */
record LinkText() implements BuiltInCheck {

    private static final Set<String> HOLLOW = Set.of(
        "here", "this", "this page", "this link", "click here", "link", "read more", "more",
        "see here", "this document", "tutaj", "tu", "ta strona", "tej stronie", "tę stronę", "tej strony",
        "ten link", "kliknij tutaj", "kliknij tu", "czytaj więcej", "więcej", "ten dokument"
    );

    private static final Pattern BARE = Pattern.compile("(?:https?|ftp|irc|file)://[^\\s\\[\\]]+");

    private static final Pattern WRITTEN = Pattern.compile("[^\\n]");

    @Override
    public RuleId id() {
        return MarkupReading.rule("LinkText");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        String bareMessage = WordingCatalog.carried().text(MarkupTextMessage.BARE_ADDRESS, language);
        return ProseRun.in(new MarkupReading(parsed))
            .stream()
            .flatMap(run -> Stream.concat(labels(run, language), bare(run, bareMessage)))
            .toList();
    }

    private static Stream<Finding> labels(ProseRun run, Language language) {
        return LinkMacro.in(run).stream().flatMap(link -> label(link, run.excluded(), language).stream());
    }

    private static Optional<Finding> label(LinkMacro link, boolean excluded, Language language) {
        String shown = link.shown();
        WordingCatalog catalog = WordingCatalog.carried();
        Optional<String> message = Optional.empty();
        if (HOLLOW.contains(shown.toLowerCase(Locale.ROOT))) {
            message = Optional.of(catalog.formatted(MarkupTextMessage.HOLLOW_LINK, language, shown));
        } else if (link.empty() && !excluded) {
            message = Optional.of(catalog.text(MarkupTextMessage.EMPTY_LINK, language));
        }
        return message.map(text -> new Finding(link.start(), text, Optional.empty()));
    }

    /*
     * An attribute definition and a bibliography entry both write an address as the value they exist
     * to carry, so neither is prose holding a bare address. Both are lines the author-written wording
     * view already sets aside, and each stands in a run of its own.
     */
    private static Stream<Finding> bare(ProseRun run, String message) {
        if (run.excluded()) {
            return Stream.empty();
        }
        StringBuilder masked = new StringBuilder(run.masked());
        LinkMacro.LINK.matcher(masked.toString())
            .results()
            .forEach(
                link -> masked.replace(
                    link.start(), link.end(), WRITTEN.matcher(link.group()).replaceAll(" ")
                )
            );
        return BARE.matcher(masked)
            .results()
            .map(address -> new Finding(run.at(address.start()), message, Optional.empty()));
    }
}
