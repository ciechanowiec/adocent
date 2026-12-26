package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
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
 * @param words      the qualifier words of the document language
 */
record SectionReferenceText(
    String written, ReferenceTargets targets, List<CrossReference> references, QualifierWords words
) {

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
        String plural = this.words().plural();
        Optional<String> sharedBefore = group.size() > 1 ? this.before(group.getFirst().start(), plural)
            : Optional.empty();
        Optional<String> sharedAfter = group.size() > 1 ? this.after(group.getLast().end(), plural) : Optional.empty();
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
        String singular = this.words().singular();
        Optional<String> before = shared.getFirst().or(() -> this.before(reference.start(), singular));
        Optional<String> after = shared.getLast().or(() -> this.after(reference.end(), singular));
        boolean wrong = this.wrong(before, after, target.heading().orElseThrow().appendix());
        boolean doubled = before.isPresent() && after.isPresent();
        boolean missing = before.isEmpty() && after.isEmpty() && !this.words().identified().matcher(
            ReferenceWords.plain(target.heading().orElseThrow().rendered())
        ).find();
        return wrong || doubled || missing;
    }

    private boolean wrong(Optional<String> before, Optional<String> after, boolean appendix) {
        String allowed = appendix ? this.words().appendix() : this.words().section();
        return before.filter(word -> !word.matches(allowed)).isPresent()
            || after.filter(word -> !word.matches(allowed)).isPresent();
    }

    private int last(int first) {
        int last = first;
        while (
            last + 1 < this.references().size() && this.words().separator().matcher(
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
        return Pattern.compile("(?iU)\\b(%s)\\s+$".formatted(words))
            .matcher(this.written().substring(0, offset).replace("*", "").replace("_", ""))
            .results().map(match -> match.group(1).toLowerCase(Locale.ROOT)).findFirst();
    }

    private Optional<String> after(int offset, String words) {
        if (!this.words().trailing()) {
            return Optional.empty();
        }
        return Pattern.compile("(?iU)^\\s+(%s)\\b".formatted(words))
            .matcher(this.written().substring(offset).replace("*", "").replace("_", ""))
            .results().map(match -> match.group(1).toLowerCase(Locale.ROOT)).findFirst();
    }
}
