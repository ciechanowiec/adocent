package eu.ciechanowiec.adocent.convert;

/**
 * Private bookmarks that carry an example's boundaries through Pandoc without visible marker text.
 *
 * @param identity the collision-free bookmark stem
 * @param role     the appearance declared by the source block
 * @param titled   whether a caption immediately precedes the opening marker
 */
record ExampleBoundary(String identity, ExampleRole role, boolean titled) {

    String opening() {
        return this.identity() + "start";
    }

    String closing() {
        return this.identity() + "end";
    }
}
