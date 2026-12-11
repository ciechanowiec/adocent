package eu.ciechanowiec.adocent.rule.source.markup;

import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The bytes of one part of a container, refused once the parts of that container read so far run
 * past the most one container is read to.
 *
 * <p>A container can compress almost any amount of repeated bytes into almost none, so the size a
 * part is stored at says nothing about the size it inflates to. The bytes are counted as they are
 * read against a count every part of the container shares, so neither one large part nor many parts
 * small enough on their own run on, and reading past the limit fails the reading of the part.
 */
public final class BoundedInput extends InputStream {

    /**
     * The most bytes the parts of one container are read to together, 256 MiB.
     */
    public static final long LARGEST = 256L * 1024 * 1024;

    private final InputStream part;

    private final String name;

    private final AtomicLong read;

    /**
     * Counts the bytes of a part.
     *
     * @param part the bytes of the part
     * @param name the name the part is stored under, for the refusal
     * @param read the bytes the parts of the same container have been read to so far
     */
    BoundedInput(InputStream part, String name, AtomicLong read) {
        this.part = part;
        this.name = name;
        this.read = read;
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
            throw new IOException(
                "The parts read up to %s hold more than %d bytes together".formatted(this.name, LARGEST)
            );
        }
    }
}
