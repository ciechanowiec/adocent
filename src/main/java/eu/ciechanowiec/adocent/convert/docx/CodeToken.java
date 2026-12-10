package eu.ciechanowiec.adocent.convert.docx;

/**
 * One token of highlighted code, with the character style it is set in.
 *
 * @param style the identifier of the character style
 * @param text  the text of the token, which may run over several lines
 */
record CodeToken(String style, String text) {
}
