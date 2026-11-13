package eu.ciechanowiec.adocent.rule.wording;

/**
 * An explicit expansion and its acronym in one offset space.
 *
 * <p>The established form writes the full name and then the short form in parentheses, as in
 * {@code gross national income (GNI)}. The short form may repeat the head word of the full name, as
 * in {@code Prezes Urzędu Ochrony Danych Osobowych (Prezes UODO)}. Every other form is a variant
 * that still introduces the acronym.
 *
 * @param term        the exact acronym spelling, including a written plural suffix
 * @param first       the offset of the full wording
 * @param offset      the offset of the acronym
 * @param name        the full name as written, with its whitespace folded to single spaces
 * @param abbreviated the short form the established form places in parentheses, with any head word
 * @param direct      whether the expansion has the established form
 */
public record AcronymExpansion(String term, int first, int offset, String name, String abbreviated, boolean direct) {

    /**
     * Gives the expansion in the established form, as the writer is asked to write it.
     *
     * @return the full name followed by the parenthesized short form
     */
    public String established() {
        return "%s (%s)".formatted(this.name(), this.abbreviated());
    }
}
