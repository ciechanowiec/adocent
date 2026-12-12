package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

/**
 * How the items of one kind of list are marked: the numbering definition lists of that kind share,
 * and the numbering each list of it is written under.
 *
 * <p>Lists that are marked alike share one numbering definition, named after the marker, and every
 * list is numbered on its own, so that each counts from its own start.
 */
public sealed interface ListMarker permits BulletMarker, NumberMarker {

    /**
     * Names the numbering definition of the marker the way Pandoc named it, which may be no valid
     * identifier of a definition.
     *
     * @return the name, the same for every list marked alike and different for lists marked otherwise
     */
    String identity();

    /**
     * Writes the numbering definition of the marker.
     *
     * @param name the identifier the definition is written under
     * @return its markup
     */
    String definition(String name);

    /**
     * Writes the numbering one list marked this way is written under.
     *
     * @param number the number of the list
     * @param name   the identifier of the numbering definition of the marker
     * @return its markup
     */
    String instance(int number, String name);
}
