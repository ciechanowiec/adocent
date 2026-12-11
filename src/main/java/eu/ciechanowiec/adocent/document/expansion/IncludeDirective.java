package eu.ciechanowiec.adocent.document.expansion;

/**
 * One written include directive, in one occurrence of the file that wrote it.
 *
 * @param occurrence the occurrence of the including file, numbered in the order the expansion met it,
 *                   with the input itself as occurrence zero
 * @param line       the one-based number of the line the directive was written on in that file
 */
record IncludeDirective(int occurrence, int line) {
}
