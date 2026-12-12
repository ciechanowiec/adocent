package eu.ciechanowiec.adocent.convert.docx.numbering;

/**
 * The two columns one level of a numbered list is laid out on.
 *
 * <p>The text of an item stands at one column and the marker of it stands a fixed distance back from
 * there, so the two together say where the marker is as well.
 *
 * @param left    the column the text of an item stands at
 * @param hanging the distance the marker stands back from it
 */
public record NumberingLevel(int left, int hanging) {
}
