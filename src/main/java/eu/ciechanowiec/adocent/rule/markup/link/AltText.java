package eu.ciechanowiec.adocent.rule.markup.link;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupTextMessage;
import eu.ciechanowiec.adocent.facts.parse.ImageAlternative;
import eu.ciechanowiec.adocent.facts.parse.NativeVisual;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Reads native authored alt values while retaining the historical unassessed inline-image subset.
 *
 * <p>Native quoting, named precedence and substitutions decide a block image's authored value.
 * A synthesized filename is not authored alt. Explicitly associated prose leaves route selection
 * unassessed rather than forcing both permitted alternatives. It does not certify equivalence.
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
    public List<Finding> findings(ParsedDocument parsed) {
        List<NativeVisual> visuals = parsed.facts().structure().references().visuals().stream()
            .filter(visual -> visual.image().isPresent()).toList();
        Set<Integer> assessed = visuals.stream().map(visual -> visual.origin().position()).collect(Collectors.toSet());
        List<MarkupLine> lines = new MarkupReading(parsed).lines();
        String message = WordingCatalog.carried().text(MarkupTextMessage.NO_ALT_TEXT, parsed.document().language());
        Stream<Finding> nativeFindings = visuals.stream().filter(visual -> missing(visual.image().orElseThrow()))
            .map(visual -> new Finding(visual.origin().span(), message, Optional.empty()));
        Stream<Finding> legacy = IntStream.range(0, lines.size()).filter(index -> !assessed.contains(index + 1))
            .mapToObj(lines::get).filter(MarkupLine::prose).flatMap(line -> on(line, message));
        return Stream.concat(nativeFindings, legacy).toList();
    }

    private static boolean missing(ImageAlternative alternative) {
        return alternative.assessed() && !alternative.decorative() && !alternative.associatedProse()
            && alternative.alt().filter(value -> value.codePoints().anyMatch(AltText::visible)).isEmpty();
    }

    private static boolean visible(int point) {
        return !Character.isWhitespace(point) && !Character.isSpaceChar(point);
    }

    private static Stream<Finding> on(MarkupLine line, String message) {
        return IMAGE.matcher(line.codeMasked())
            .results()
            .filter(image -> image.group(1).split(SEPARATOR, TWO_PARTS)[0].isBlank())
            .map(
                image -> new Finding(
                    line.at(image.start() + 1),
                    message,
                    Optional.empty()
                )
            );
    }
}
