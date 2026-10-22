package eu.ciechanowiec.adocent.rule.readability;

/**
 * A measurement of prose that can be taken apart paragraph by paragraph.
 *
 * <p>A measure of the whole document is read from counts that add up over its paragraphs, so the
 * measure of the document without one paragraph is the measure of the counts left once the counts of
 * that paragraph are taken away. That is what lets a rule say which paragraphs a document-wide
 * figure stands over its cap because of.
 *
 * @param <T> the kind of measurement, so that taking one away gives a measurement of the same kind
 */
interface Tally<T extends Tally<T>> {

    /**
     * Takes the counts of one part away.
     *
     * @param part the measurement of a part of this prose
     * @return the measurement of the prose left without that part
     */
    T without(T part);

    /**
     * Gives the figure the counts make.
     *
     * @return the figure, or zero when the counts hold no prose
     */
    double value();

    /**
     * Says whether the counts hold any prose.
     *
     * @return whether no word is counted
     */
    boolean empty();
}
