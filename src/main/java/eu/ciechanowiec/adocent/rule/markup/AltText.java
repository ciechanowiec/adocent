package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects an image carrying no alt text.
 *
 * <p>Alt text is what the figure says to a reader who cannot see it, which is every reader whose
 * screen reader is speaking, whose image failed to load, and whose search index is reading the page.
 * The alt text is the first positional attribute of the image macro, so empty brackets carry none,
 * and so do brackets that open with a comma and jump straight to a named attribute.
 */
record AltText() implements BuiltInCheck {

    private static final Pattern IMAGE = Pattern.compile("image:{1,2}[^\\[\\]\\s]+\\[([^]]*)]");

    private static final String SEPARATOR = ",";

    private static final int TWO_PARTS = 2;

    @Override
    public RuleId id() {
        return MarkupReading.rule("AltText");
    }

    @Override
    public List<Finding> findings(Document document) {
        return new MarkupReading(document).prose().stream().flatMap(AltText::on).toList();
    }

    private static Stream<Finding> on(MarkupLine line) {
        return IMAGE.matcher(line.codeMasked())
            .results()
            .filter(image -> image.group(1).split(SEPARATOR, TWO_PARTS)[0].isBlank())
            .map(
                image -> new Finding(
                    line.at(image.start() + 1),
                    "Image carries no alt text stating what the figure shows",
                    Optional.empty()
                )
            );
    }
}
