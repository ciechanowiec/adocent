package eu.ciechanowiec.adocent.convert.docx;

/**
 * How the items of one kind of list are marked: the numbering definition lists of that kind share,
 * and the numbering each list of it is written under.
 *
 * <p>Lists that are marked alike share one numbering definition, named after the marker, and every
 * list is numbered on its own, so that each counts from its own start.
 */
sealed interface ListMarker permits BulletMarker, NumberMarker {

    /**
     * Names the numbering definition of the marker.
     *
     * @return the name, the same for every list marked alike
     */
    String identity();

    /**
     * Writes the numbering definition of the marker.
     *
     * @return its markup
     */
    String definition();

    /**
     * Writes the numbering one list marked this way is written under.
     *
     * @param number the number of the list
     * @return its markup
     */
    String instance(int number);
}
