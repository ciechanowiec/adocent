package eu.ciechanowiec.adocent.document.inline;

import java.util.Optional;

/**
 * One supported reference occurrence before target resolution or wording policy.
 *
 * @param target the exact target, without joining wrapped identifier fragments
 * @param text   the authored display text, including literal whitespace and line breaks
 * @param macro  whether the occurrence uses xref rather than angle brackets
 * @param start  the opening offset in the original text
 * @param end    the offset immediately after the closing delimiter
 */
public record CrossReference(String target, String text, boolean macro, int start, int end) {

    /**
     * Gives the wording supplied by this notation without treating angle labels as attribute lists.
     *
     * @return supplied wording, absent when this occurrence uses its target's default label
     */
    public Optional<String> supplied() {
        return this.macro() ? new ReferenceText(this.text()).supplied()
            : Optional.of(this.text().stripLeading()).filter(wording -> !wording.isEmpty());
    }

    /**
     * Distinguishes current-document addressing from a separate document path.
     *
     * @return whether the target uses a fragment or a native no-path reference
     */
    public boolean local() {
        boolean file = this.macro() && this.target().contains(".");
        boolean fragment = !this.target().contains("#") && !file;
        return this.target().startsWith("#") || fragment;
    }

    /**
     * Gives the fragment without removing meaningful target whitespace.
     *
     * @return the local fragment spelling
     */
    public String identifier() {
        return this.target().startsWith("#") ? this.target().substring(1) : this.target();
    }
}
