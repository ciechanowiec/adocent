package eu.ciechanowiec.adocent.convert.docx.box;

/**
 * Private bookmarks that carry the boundaries of a boxed block through the DOCX writer without visible marker text.
 *
 * @param identity the collision-free bookmark stem
 * @param look     the appearance the source block declares
 * @param titled   whether a caption immediately precedes the opening marker
 */
public record BoxBoundary(String identity, BoxLook look, boolean titled) {

    /**
     * Names the bookmark that opens the block.
     *
     * @return the name of the opening bookmark
     */
    public String opening() {
        return this.identity() + "start";
    }

    /**
     * Names the bookmark that closes the block.
     *
     * @return the name of the closing bookmark
     */
    public String closing() {
        return this.identity() + "end";
    }
}
