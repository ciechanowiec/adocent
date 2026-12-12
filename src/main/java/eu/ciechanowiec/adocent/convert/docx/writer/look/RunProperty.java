package eu.ciechanowiec.adocent.convert.docx.writer.look;

/**
 * One property of a run, under the name its element carries.
 *
 * <p>The properties of a run are written ordered by that name, so the order the formatting was
 * nested in decides nothing but the order among properties of the same name.
 *
 * @param name   the local name of the element, which the properties of a run are ordered by
 * @param markup the element as it is written
 */
record RunProperty(String name, String markup) {
}
