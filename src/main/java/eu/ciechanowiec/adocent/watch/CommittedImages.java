package eu.ciechanowiec.adocent.watch;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * The images a preview shows as the last commit holds them, each kept under the name of its Git
 * object.
 *
 * <p>The copy of adocent inside the image sends the bytes of an object once, and the host keeps them
 * for as long as the rendering it shows still names the object. An object the latest rendering no
 * longer names is forgotten, so the host never answers for an image the preview no longer shows.
 *
 * @param images the committed image held under each object name
 */
record CommittedImages(Map<String, CommittedImage> images) {

    /**
     * No committed image at all.
     */
    static final CommittedImages NONE = new CommittedImages(Map.of());

    /**
     * The shape of a Git object name, for SHA-1 and SHA-256 repositories alike.
     */
    static final Pattern OBJECT = Pattern.compile("[0-9a-f]{40}(?:[0-9a-f]{24})?");

    CommittedImages {
        images = Map.copyOf(images);
    }

    @Override
    public Map<String, CommittedImage> images() {
        return Map.copyOf(this.images);
    }

    /**
     * Names the objects held.
     *
     * @return the name of every object whose bytes are held
     */
    Set<String> held() {
        return this.images().keySet();
    }

    /**
     * Gives the committed image held under one object name.
     *
     * @param object the object name
     * @return the image, or nothing when no image is held under the name
     */
    Optional<CommittedImage> at(String object) {
        return Optional.ofNullable(this.images().get(object));
    }

    /**
     * Keeps the committed images one rendering shows as they were, and forgets the others.
     *
     * <p>An image takes its bytes from those the rendering's answer carries, or otherwise from those
     * already held. An image with neither, or with an object name or bytes that aren't well-formed,
     * isn't held, so the preview shows it only as it is.
     *
     * @param pictures every image of the rendering that differs from the last commit
     * @param blobs    the {@link Base64} bytes of each committed object the answer carries, by object name
     * @return the committed images the rendering shows
     */
    CommittedImages next(JsonNode pictures, JsonNode blobs) {
        Map<String, CommittedImage> kept = pictures.valueStream()
            .filter(picture -> picture.path("path").isString())
            .filter(picture -> named(picture.path("was")))
            .flatMap(picture -> this.kept(picture, blobs).stream())
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue, (first, _) -> first));
        return new CommittedImages(kept);
    }

    /**
     * Tells whether a field holds a well-formed object name.
     *
     * @param field the field
     * @return whether the field is a string naming a Git object
     */
    static boolean named(JsonNode field) {
        return field.isString() && OBJECT.matcher(field.asString()).matches();
    }

    private Optional<Map.Entry<String, CommittedImage>> kept(JsonNode picture, JsonNode blobs) {
        String object = picture.path("was").asString();
        String type = new ContentType(Path.of(picture.path("path").asString())).value();
        return decoded(blobs.path(object))
            .map(bytes -> new CommittedImage(type, bytes))
            .or(() -> this.at(object))
            .map(image -> Map.entry(object, image));
    }

    private static Optional<ByteBuffer> decoded(JsonNode carried) {
        return Optional.of(carried).filter(JsonNode::isString).flatMap(text -> base64(text.asString()));
    }

    private static Optional<ByteBuffer> base64(String text) {
        try {
            return Optional.of(ByteBuffer.wrap(Base64.getDecoder().decode(text)));
        } catch (IllegalArgumentException _) {
            return Optional.empty();
        }
    }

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
}
