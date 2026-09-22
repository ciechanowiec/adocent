package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.CrossReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Resolved title references and one-sided, target-appropriate qualifiers in one native paragraph.
 *
 * @param written    the original paragraph source
 * @param targets    the available target facts
 * @param references live source references
 */
record SectionReferenceText(String written, ReferenceTargets targets, List<CrossReference> references) {

    private static final Pattern SEPARATOR = Pattern.compile(
        "(?i)\\s*(?:,\\s*(?:(?:and|or)\\s+)?|(?:and|or)\\s+)"
    );

    private static final String SINGULAR = "section|chapter|appendix";

    private static final String PLURAL = "sections|chapters|appendices";

    private static final String IDENTIFIER = "(?:[0-9]+(?:\\.[0-9]+)*|[a-z]|[ivxlcdm]+)";

    private static final Pattern IDENTIFIED = Pattern.compile(
        "(?i)^(?:(?:section|chapter)\\s+" + IDENTIFIER + "\\b|appendix(?:\\s+"
            + IDENTIFIER + "\\b|\\s*[:.-]|$))"
    );

    SectionReferenceText {
        references = List.copyOf(references);
    }

    /**
     * Gives title references whose qualifier is absent, duplicated or wrong for their native role.
     *
     * @return each defective occurrence once
     */
    List<CrossReference> defects() {
        List<CrossReference> defects = new ArrayList<>();
        int first = 0;
        while (first < this.references().size()) {
            int last = this.last(first);
            defects.addAll(this.inGroup(this.references().subList(first, last + 1)));
            first = last + 1;
        }
        return List.copyOf(defects);
    }

    private List<CrossReference> inGroup(List<CrossReference> group) {
        Optional<String> sharedBefore = group.size() > 1 ? this.before(group.getFirst().start(), PLURAL) : Optional
            .empty();
        Optional<String> sharedAfter = group.size() > 1 ? this.after(group.getLast().end(), PLURAL) : Optional.empty();
        return group.stream().filter(
            reference -> this.targets().resolve(reference)
                .filter(target -> target.heading().isPresent())
                .filter(target -> this.title(reference, target))
                .filter(target -> this.defective(reference, target, List.of(sharedBefore, sharedAfter)))
                .isPresent()
        ).toList();
    }

    private boolean title(CrossReference reference, ReferenceTarget target) {
        String shown = reference.supplied().map(ReferenceWords::plain)
            .orElseGet(() -> this.shown(target));
        String title = ReferenceWords.plain(target.heading().orElseThrow().rendered());
        return shown.equals(title) || unquoted(shown).equals(title);
    }

    private static String unquoted(String text) {
        boolean quoted = text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"");
        return quoted ? text.substring(1, text.length() - 1) : text;
    }

    private String shown(ReferenceTarget target) {
        return ReferenceWords.plain(target.label().orElseGet(() -> target.heading().orElseThrow().rendered()));
    }

    private boolean defective(
        CrossReference reference, ReferenceTarget target, List<Optional<String>> shared
    ) {
        Optional<String> before = shared.getFirst().or(() -> this.before(reference.start(), SINGULAR));
        Optional<String> after = shared.getLast().or(() -> this.after(reference.end(), SINGULAR));
        boolean wrong = wrong(before, after, target.heading().orElseThrow().appendix());
        boolean doubled = before.isPresent() && after.isPresent();
        boolean missing = before.isEmpty() && after.isEmpty() && !IDENTIFIED.matcher(
            ReferenceWords.plain(target.heading().orElseThrow().rendered())
        ).find();
        return wrong || doubled || missing;
    }

    private static boolean wrong(Optional<String> before, Optional<String> after, boolean appendix) {
        String allowed = appendix ? "appendix|appendices" : "section|sections";
        return before.filter(word -> !word.matches(allowed)).isPresent()
            || after.filter(word -> !word.matches(allowed)).isPresent();
    }

    private int last(int first) {
        int last = first;
        while (
            last + 1 < this.references().size() && SEPARATOR.matcher(
                this.written().substring(
                    this.references().get(last).end(), this.references().get(last + 1).start()
                )
            ).matches()
        ) {
            last += 1;
        }
        return last;
    }

    private Optional<String> before(int offset, String words) {
        return Pattern.compile("(?i)\\b(" + words + ")\\s+$")
            .matcher(this.written().substring(0, offset).replace("*", "").replace("_", ""))
            .results().map(match -> match.group(1).toLowerCase(Locale.ROOT)).findFirst();
    }

    private Optional<String> after(int offset, String words) {
        return Pattern.compile("(?i)^\\s+(" + words + ")\\b")
            .matcher(this.written().substring(offset).replace("*", "").replace("_", ""))
            .results().map(match -> match.group(1).toLowerCase(Locale.ROOT)).findFirst();
    }
}
