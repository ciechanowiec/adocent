package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Exact Korean labels in an exported DOCX, independent of Word's repeating native counter.
 *
 * <p>Each item retains its list properties but points at a numbering instance whose level text is
 * the computed label. The original list identity determines its ordinal and restart. Existing fixed
 * labels are left alone, so formatting twice neither duplicates definitions nor renumbers edited
 * items. Reordering these items requires another export from the AsciiDoc source.
 */
@UtilityClass
public final class FixedKoreanLabels {

    private static final String DOCUMENT = "word/document.xml";

    private static final String CLOSING = "</w:numbering>";

    private static final String ALPHABET = "ㄱㄴㄷㄹㅁㅂㅅㅇㅈㅊㅋㅌㅍㅎ";

    private static final Pattern NUMBERS = Pattern.compile(
        "<w:num w:numId=\"(\\d+)\">(.*?)</w:num>", Pattern.DOTALL
    );

    private static final Pattern SHARED = Pattern.compile(
        "<w:abstractNumId w:val=\"" + OrderedLevels.ABSTRACT_ID + "\"\\s*/>"
    );

    private static final Pattern OVERRIDE = Pattern.compile(
        "<w:lvlOverride w:ilvl=\"" + OrderedLevels.KOREAN_LEVEL + "\">(.*?)</w:lvlOverride>",
        Pattern.DOTALL
    );

    private static final Pattern START = Pattern.compile("<w:startOverride w:val=\"(-?\\d+)\"");

    private static final Pattern REFERENCE = Pattern.compile("<w:numId w:val=\"\\d+\"\\s*/>");

    private static final XmlRewrite PARAGRAPHS = XmlRewrite.paragraphs();

    /**
     * Replaces native Korean counters while preserving the surrounding document parts.
     *
     * @param archive the archive after its ordered numbering has been unified
     * @return the archive with exact Korean markers
     */
    public static DocxArchive applied(DocxArchive archive) {
        String part = NumberingPart.name();
        String numbering = archive.text(part);
        if (!archive.carries(DOCUMENT) || !numbering.contains(CLOSING)) {
            return archive;
        }
        Map<String, Integer> ordinals = starting(numbering);
        int first = NUMBERS.matcher(numbering).results()
            .mapToInt(number -> Integer.parseInt(number.group(1))).max().orElse(0) + 1;
        List<String> added = new ArrayList<>();
        String document = PARAGRAPHS.in(
            archive.text(DOCUMENT), paragraph -> fixed(paragraph.group(), ordinals, added, first)
        );
        return added.isEmpty() ? archive : archive.with(DOCUMENT, document).with(
            part, XmlRewrite.once(numbering, CLOSING, String.join("", added) + CLOSING)
        );
    }

    private static Map<String, Integer> starting(String numbering) {
        Map<String, Integer> starts = new LinkedHashMap<>();
        NUMBERS.matcher(numbering).results()
            .filter(number -> SHARED.matcher(number.group(2)).find())
            .forEach(number -> start(number).ifPresent(value -> starts.put(number.group(1), value)));
        return starts;
    }

    private static Optional<Integer> start(MatchResult number) {
        String override = OVERRIDE.matcher(number.group(2)).results()
            .map(level -> level.group(1)).findFirst().orElse("");
        return override.contains("<w:lvlText") ? Optional.empty() : Optional.of(
            START.matcher(override).results().map(start -> Integer.parseInt(start.group(1))).findFirst().orElse(1)
        );
    }

    private static String fixed(
        String paragraph, Map<String, Integer> ordinals, List<String> added, int first
    ) {
        return ListReference.in(paragraph)
            .filter(reference -> reference.level() == OrderedLevels.KOREAN_LEVEL)
            .filter(reference -> ordinals.containsKey(reference.number()))
            .map(
                reference -> {
                    int ordinal = Objects.requireNonNull(ordinals.get(reference.number()));
                    ordinals.put(reference.number(), ordinal + 1);
                    int identifier = first + added.size();
                    added.add(definition(identifier, label(ordinal)));
                    return REFERENCE.matcher(paragraph)
                        .replaceFirst("<w:numId w:val=\"" + identifier + "\" />");
                }
            ).orElse(paragraph);
    }

    private static String definition(int identifier, String label) {
        return "<w:num w:numId=\"" + identifier + "\"><w:abstractNumId w:val=\""
            + OrderedLevels.ABSTRACT_ID + "\" /><w:lvlOverride w:ilvl=\"" + OrderedLevels.KOREAN_LEVEL
            + "\">" + OrderedLevels.koreanLevel(label) + "</w:lvlOverride></w:num>";
    }

    private static String label(int ordinal) {
        if (ordinal < 1) {
            return Integer.toString(ordinal);
        }
        StringBuilder label = new StringBuilder();
        for (int remaining = ordinal; remaining > 0; remaining = (remaining - 1) / ALPHABET.length()) {
            label.append(ALPHABET.charAt((remaining - 1) % ALPHABET.length()));
        }
        return label.reverse().toString();
    }
}
