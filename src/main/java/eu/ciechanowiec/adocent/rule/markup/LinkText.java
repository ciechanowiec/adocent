package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a bare address, and link text that names no claim.
 *
 * <p>The link text is the phrase the source substantiates, so the sentence keeps its meaning when
 * the markup is stripped from it. A bare address states nothing about what stands at the other end,
 * and a word like "here" states less than nothing: it asks the reader to follow the link to find out
 * what the sentence was saying. The {@code xref} macro is not held to this, because its empty
 * brackets are the correct form and inherit the title of the target.
 */
record LinkText() implements BuiltInCheck {

    private static final Set<String> HOLLOW = Set.of(
        "here", "this", "this page", "this link", "click here", "link", "read more", "more",
        "see here", "this document"
    );

    private static final Pattern BARE = Pattern.compile("https?://[^\\s\\[\\]]+");

    private static final String SPACE = " ";

    @Override
    public RuleId id() {
        return MarkupReading.rule("LinkText");
    }

    @Override
    public List<Finding> findings(Document document) {
        MarkupReading reading = new MarkupReading(document);
        Set<Integer> excluded = reading.excluded();
        return reading.prose()
            .stream()
            .flatMap(line -> Stream.concat(hollow(line), bare(line, excluded.contains(line.number()))))
            .toList();
    }

    private static Stream<Finding> hollow(MarkupLine line) {
        return LinkMacro.in(line)
            .stream()
            .filter(link -> HOLLOW.contains(link.shown().toLowerCase(Locale.ROOT)))
            .map(
                link -> new Finding(
                    line.at(link.column()),
                    "Link text '%s' names no claim, where the link text is the phrase the source "
                        .formatted(link.shown()) + "substantiates",
                    Optional.empty()
                )
            );
    }

    /*
     * An attribute definition and a bibliography entry both write an address as the value they exist
     * to carry, so neither is prose holding a bare address. Both are lines the author-written wording
     * view already sets aside.
     */
    private static Stream<Finding> bare(MarkupLine line, boolean excluded) {
        return excluded
            ? Stream.empty()
            : BARE.matcher(LinkMacro.LINK.matcher(line.codeMasked()).replaceAll(SPACE))
                .results()
                .map(
                    address -> new Finding(
                        line.at(address.start() + 1),
                        "Bare address in prose states nothing about what stands at the other end of it",
                        Optional.empty()
                    )
                );
    }
}
