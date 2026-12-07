package eu.ciechanowiec.adocent.worker;

import eu.ciechanowiec.adocent.convert.PreviewPicture;
import eu.ciechanowiec.adocent.host.BlobBatch;
import eu.ciechanowiec.adocent.host.ExternalAnswer;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * How the local images of a rendering differ from the last commit of the project repository.
 *
 * <p>Each image is compared byte for byte with the file the commit holds at its path, so a file whose
 * bytes changed counts as changed whether or not its picture looks different. An image the commit
 * doesn't hold, because Git doesn't track it yet or because the repository has no commit at all, is
 * added. Only regular files the commit holds are compared, so a symbolic link in the commit is no
 * picture of the image. Every path is passed to Git literally.
 *
 * <p>The committed bytes of a changed image travel only to a host that doesn't already hold them,
 * because the host names the objects it holds in every request.
 *
 * @param root the project repository root as this side sees it
 * @param git  the Git asked about the repository, which is asked as a document run asks it
 */
record CommittedPictures(Path root, GitProgram git) {

    private static final List<String> OPTIONS = List.of("--no-replace-objects", "--literal-pathspecs");

    private static final Pattern RECORD = Pattern.compile("\0");

    private static final Pattern FIELDS = Pattern.compile("[ \t]");

    private static final int OBJECT_AT = 2;

    private static final int PATH_AT = 3;

    private static final int FIELD_COUNT = 4;

    private static final String REGULAR = "100";

    CommittedPictures {
        git = git.documentary();
    }

    /**
     * Compares each image with the last commit.
     *
     * <p>The comparison serves the reader of a preview and never decides one, so an image Git can't
     * compare is left without a change rather than stopping the rendering it belongs to.
     *
     * @param pictures the images the rendering shows
     * @param held     the objects whose bytes the host already holds
     * @return every image that differs, in the order given, and the bytes of each committed object
     *         the host doesn't hold yet
     */
    PictureChanges of(List<PreviewPicture> pictures, Set<String> held) {
        try {
            return pictures.isEmpty() ? PictureChanges.NONE : this.compared(pictures, held);
        } catch (FailedRunException | IOException | UncheckedIOException _) {
            return PictureChanges.NONE;
        }
    }

    private PictureChanges compared(List<PreviewPicture> pictures, Set<String> held) throws IOException {
        Map<String, String> objects = this.objects(pictures.stream().map(PreviewPicture::path).toList());
        Map<String, byte[]> committed = this.contents(objects.values());
        List<PictureChange> changes = pictures.stream()
            .flatMap(picture -> this.compared(picture, Optional.ofNullable(objects.get(picture.path())), committed))
            .toList();
        Set<String> shown = changes.stream().flatMap(change -> change.was().stream())
            .collect(Collectors.toUnmodifiableSet());
        Map<String, String> blobs = committed.entrySet().stream()
            .filter(blob -> shown.contains(blob.getKey()) && !held.contains(blob.getKey()))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, blob -> encoded(blob.getValue())));
        return new PictureChanges(changes, blobs);
    }

    /*
     * An image is left out when it shows nothing to compare, or when its bytes match those the last
     * commit holds at its path.
     */
    private Stream<PictureChange> compared(
        PreviewPicture picture, Optional<String> object, Map<String, byte[]> committed
    ) {
        Optional<byte[]> now = this.read(picture.path());
        boolean isUnchanged = now.isEmpty() || object
            .map(name -> Arrays.equals(now.orElseThrow(), committed.get(name)))
            .orElse(false);
        return isUnchanged ? Stream.empty() : Stream.of(new PictureChange(picture.path(), object, picture.uses()));
    }

    /*
     * An image file that is gone, or that a symbolic link stands in for, shows nothing to compare,
     * which the rendering already shows as a missing image.
     */
    private Optional<byte[]> read(String path) {
        try {
            Path file = new ProjectRepository(this.root()).required(this.root().resolve(path)).value();
            return Files.isRegularFile(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty();
        } catch (FailedRunException | IOException _) {
            return Optional.empty();
        }
    }

    /*
     * The object at each path the last commit holds as a regular file. A repository without a commit
     * holds none.
     */
    private Map<String, String> objects(Collection<String> paths) throws IOException {
        boolean committed = this.answer(List.of("rev-parse", "--verify", "--quiet", "HEAD^{commit}"), "")
            .code() == 0;
        if (!committed) {
            return Map.of();
        }
        List<String> question = Stream.concat(Stream.of("ls-tree", "-r", "-z", "HEAD", "--"), paths.stream()).toList();
        String listed = new String(this.required(question, ""), StandardCharsets.UTF_8);
        return RECORD.splitAsStream(listed)
            .map(entry -> FIELDS.split(entry, FIELD_COUNT))
            .filter(fields -> fields.length == FIELD_COUNT && fields[0].startsWith(REGULAR))
            .collect(Collectors.toUnmodifiableMap(fields -> fields[PATH_AT], fields -> fields[OBJECT_AT]));
    }

    private Map<String, byte[]> contents(Collection<String> objects) throws IOException {
        List<String> asked = objects.stream().distinct().toList();
        if (asked.isEmpty()) {
            return Map.of();
        }
        byte[] output = this.required(List.of("cat-file", "--batch"), String.join("\n", asked) + "\n");
        List<byte[]> contents = new BlobBatch(output).contents(asked);
        return IntStream.range(0, asked.size()).boxed()
            .collect(Collectors.toUnmodifiableMap(asked::get, contents::get));
    }

    private byte[] required(List<String> question, String input) throws IOException {
        ExternalAnswer answer = this.answer(question, input);
        if (answer.code() != 0) {
            throw new FailedRunException("Git could not read the images of the last commit");
        }
        return answer.bytes();
    }

    private ExternalAnswer answer(List<String> question, String input) throws IOException {
        return this.git().transcript(OPTIONS, this.root(), question, input).answer();
    }

    private static String encoded(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * The images of a rendering that differ from the last commit, with the committed bytes a host
     * still needs to show them as they were.
     *
     * @param changes every image that differs
     * @param blobs   the {@link Base64} bytes of each committed object the host doesn't hold yet, by object name
     */
    record PictureChanges(List<PictureChange> changes, Map<String, String> blobs) {

        static final PictureChanges NONE = new PictureChanges(List.of(), Map.of());

        PictureChanges {
            changes = List.copyOf(changes);
            blobs = Map.copyOf(blobs);
        }

        @Override
        public List<PictureChange> changes() {
            return List.copyOf(this.changes);
        }

        @Override
        public Map<String, String> blobs() {
            return Map.copyOf(this.blobs);
        }

        /**
         * Writes every image that differs, as the answer about a rendering carries it.
         *
         * @return the images, as an array of objects
         */
        JsonNode written() {
            ArrayNode written = JsonMapper.shared().createArrayNode();
            this.changes().forEach(change -> change.written(written));
            return written;
        }

        /**
         * Writes the committed bytes the host still needs, as the answer about a rendering carries them.
         *
         * @return the bytes of each object, by object name, in the order of the names
         */
        JsonNode carried() {
            ObjectNode carried = JsonMapper.shared().createObjectNode();
            new TreeMap<>(this.blobs()).forEach(carried::put);
            return carried;
        }
    }
}
