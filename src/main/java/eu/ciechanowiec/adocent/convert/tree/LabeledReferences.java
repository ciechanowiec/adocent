package eu.ciechanowiec.adocent.convert.tree;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Bibliography labels written only into the opening references of actual citation items.
 *
 * @param labels the displayed label keyed by bibliography anchor
 */
record LabeledReferences(Map<String, String> labels) {

    LabeledReferences {
        labels = Map.copyOf(labels);
    }

    @Override
    public Map<String, String> labels() {
        return Map.copyOf(this.labels);
    }

    /**
     * Retains the labels the DOCX route must make explicit.
     *
     * @param bibliography the parsed bibliography entries
     * @return the labels, with unlabeled entries retaining their anchor text
     */
    static LabeledReferences of(Collection<BibliographyEntry> bibliography) {
        return new LabeledReferences(
            bibliography.stream().collect(
                Collectors.toUnmodifiableMap(
                    entry -> entry.anchor().id(), LabeledReferences::label, (_, later) -> later
                )
            )
        );
    }

    /**
     * Labels the leading reference without touching any reference-like quotation text.
     *
     * @param item the actual citation item
     * @param text the item after quotation display preparation
     * @return the item with its opening reference labeled when a label is available
     */
    String in(CitedItem item, String text) {
        return item.reference().filter(this.labels()::containsKey)
            .map(
                reference -> "<<" + reference + "," + this.labels().get(reference) + ">>"
                    + text.substring(reference.length() + 4)
            ).orElse(text);
    }

    private static String label(BibliographyEntry entry) {
        return entry.label().isEmpty() ? entry.anchor().id() : entry.label();
    }
}
