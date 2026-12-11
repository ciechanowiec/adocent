package eu.ciechanowiec.adocent.convert;

/**
 * Private bookmarks that carry the boundaries of a boxed block through the DOCX writer without visible marker text.
 *
 * @param identity the collision-free bookmark stem
 * @param look     the appearance the source block declares
 * @param titled   whether a caption immediately precedes the opening marker
 */
record BoxBoundary(String identity, BoxLook look, boolean titled) {

    String opening() {
        return this.identity() + "start";
    }

    String closing() {
        return this.identity() + "end";
    }
}
