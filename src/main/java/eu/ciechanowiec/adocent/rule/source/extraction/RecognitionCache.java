package eu.ciechanowiec.adocent.rule.source.extraction;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.resource.JarVersion;
import eu.ciechanowiec.adocent.rule.source.recognition.RecognitionModels;
import eu.ciechanowiec.adocent.rule.source.recognition.RecognizedText;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

/**
 * The text the recognition models read in the archived sources of a project, kept between runs.
 *
 * <p>Recognizing a picture is the slowest thing a run does, and a picture is recognized as the same
 * text on every run, so the text is written down under {@code .adocent/cache/recognition/} and read
 * back on the next run instead of being recognized again. An entry is named by the digest of the
 * bytes it was read from, so a picture that changed is recognized afresh, and the entries of a run
 * lie in a directory named by the digest of the models and the version that read them, so a run
 * reads back only what the same models under the same version read. An empty entry says the models
 * recognized nothing.
 *
 * <p>The version is part of the name because a change to how a picture is prepared or decoded
 * changes what is read as much as a changed model does, and a release is the unit such a change
 * ships in. A copy of adocent built from sources keeps its entries across such an edit, so the
 * directory is deleted by hand when the classes that recognize a picture are edited.
 *
 * <p>The cache directory ignores itself in version control through the {@code .gitignore} written
 * into it, so nothing under it is ever committed and the repository's own {@code .gitignore} is
 * left alone.
 *
 * <p>The cache is a convenience and never a verdict: an entry that cannot be written or read is
 * passed over, and the picture is recognized the way it would have been without one. Deleting the
 * directory changes no finding.
 *
 * @param repository the project whose sources are recognized
 */
public record RecognitionCache(ProjectRepository repository) {

    private static final Path DIRECTORY = Path.of(".adocent", "cache");

    private static final String RECOGNITION = "recognition";

    private static final String IGNORE = ".gitignore";

    private static final String EVERYTHING = "*\n";

    private static final String STAGED = ".staged-";

    private static final String NOTHING = "";

    private static final String ALGORITHM = "SHA-256";

    private static final String NAMESPACE = namespace();

    /**
     * Reads back what the models read in a source on an earlier run.
     *
     * @param state the source, with the digest of its bytes
     * @return the reading, or nothing when no run has written one down for those bytes
     */
    public Optional<ReadText> remembered(ArchiveState state) {
        return this.entry(state).flatMap(RecognitionCache::read);
    }

    /**
     * Writes down what the models read in a source, for the runs to come.
     *
     * <p>Only a recognized reading is written down, because text read straight out of a source is
     * read again as fast as it is read back.
     *
     * @param state the source, with the digest of its bytes
     * @param read  what was read in it
     */
    public void remember(ArchiveState state, ReadText read) {
        if (read.recognized()) {
            this.entry(state).ifPresent(entry -> this.written(entry, kept(read)));
        }
    }

    /*
     * A source whose bytes could not be digested has no name to be kept under, and an entry that
     * passes through a symbolic link lies outside what a run may touch.
     */
    private Optional<SafePath> entry(ArchiveState state) {
        return Optional.of(state.digest())
            .filter(digest -> !digest.isEmpty())
            .map(digest -> this.recognition().resolve(digest))
            .flatMap(this.repository()::verified);
    }

    private Path recognition() {
        return this.repository().root().resolve(DIRECTORY).resolve(RECOGNITION).resolve(NAMESPACE);
    }

    private static String kept(ReadText read) {
        return new RecognizedText(read.text().orElse(NOTHING), read.columns()).written();
    }

    private static Optional<ReadText> read(SafePath entry) {
        try {
            return Optional.of(ReadText.recognized(Optional.of(RecognizedText.kept(Files.readString(entry.value())))));
        } catch (IOException _) {
            return Optional.empty();
        }
    }

    /*
     * The entry is written beside its place and moved into it in one step, so a run that reads while
     * another writes reads either nothing or the whole entry. A cache that cannot be written is no
     * cache, and the reading stands.
     */
    private void written(SafePath entry, String text) {
        Path place = entry.value();
        try {
            Files.createDirectories(place.getParent());
            this.ignored();
            Path staged = Files.createTempFile(place.getParent(), STAGED, NOTHING);
            Files.writeString(staged, text);
            Files.move(staged, place, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException _) {
            // The reading is kept in memory for the rest of the run, and the next run recognizes again.
        }
    }

    /*
     * The ignore file is written once, by whichever run first writes an entry, and two threads
     * writing it at once write the same bytes.
     */
    private void ignored() throws IOException {
        Path ignore = this.repository().root().resolve(DIRECTORY).resolve(IGNORE);
        try {
            Files.writeString(ignore, EVERYTHING, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException _) {
            // Another run, or another thread of this one, has written it.
        }
    }

    /*
     * The digests of the models and the version are digested one after the other, which digests the
     * same bytes as their concatenation.
     */
    private static String namespace() {
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            RecognitionModels.identity().forEach(named -> digest.update(named.getBytes(StandardCharsets.UTF_8)));
            digest.update(new JarVersion().reported().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new FailedRunException("The runtime offers no %s digest".formatted(ALGORITHM), exception);
        }
    }
}
