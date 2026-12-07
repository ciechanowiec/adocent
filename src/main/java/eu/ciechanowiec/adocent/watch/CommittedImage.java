package eu.ciechanowiec.adocent.watch;

import java.nio.ByteBuffer;

/**
 * One image as the last commit holds it.
 *
 * @param type  the content type the image is served as, read from the suffix of its file name
 * @param bytes the committed bytes
 */
record CommittedImage(String type, ByteBuffer bytes) {

    CommittedImage {
        bytes = bytes.asReadOnlyBuffer();
    }

    @Override
    public ByteBuffer bytes() {
        return this.bytes.asReadOnlyBuffer();
    }

    byte[] body() {
        ByteBuffer read = this.bytes();
        byte[] body = new byte[read.remaining()];
        read.get(body);
        return body;
    }
}
