package eu.ciechanowiec.adocent.rule.source;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The bytes of one part of a container, refused once they run past the most a part is read to.
 *
 * <p>A container can compress almost any amount of repeated bytes into almost none, so the size a
 * part is stored at says nothing about the size it inflates to. The bytes are counted as they are
 * read, and reading past the limit fails the reading of the part rather than running on.
 */
final class BoundedInput extends InputStream {

    /**
     * The most bytes one part is read to, 256 MiB.
     */
    static final long LARGEST = 256L * 1024 * 1024;

    private final InputStream part;

    private final String name;

    private final AtomicLong read;

    /**
     * Counts the bytes of a part.
     *
     * @param part the bytes of the part
     * @param name the name the part is stored under, for the refusal
     */
    BoundedInput(InputStream part, String name) {
        this.part = part;
        this.name = name;
        this.read = new AtomicLong();
    }

    @Override
    public int read() throws IOException {
        int value = this.part.read();
        this.counted(Integer.signum(value + 1));
        return value;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        int count = this.part.read(buffer, offset, length);
        this.counted(Math.max(count, 0));
        return count;
    }

    @Override
    public void close() throws IOException {
        this.part.close();
    }

    private void counted(long bytes) throws IOException {
        if (this.read.addAndGet(bytes) > LARGEST) {
            throw new IOException("The part %s holds more than %d bytes".formatted(this.name, LARGEST));
        }
    }
}
