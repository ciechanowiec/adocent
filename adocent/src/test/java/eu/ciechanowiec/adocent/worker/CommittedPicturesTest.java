package eu.ciechanowiec.adocent.worker;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.convert.PreviewMark;
import eu.ciechanowiec.adocent.convert.PreviewPicture;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommittedPicturesTest {

    private static final String IMAGE = "images/plan.png";

    private static final String OTHER = "images/flow.png";

    private static final byte[] COMMITTED = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0, 1};

    private static final byte[] CHANGED = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0, 2};

    private static final List<PreviewMark> USES = List.of(
        new PreviewMark("README.adoc", 3), new PreviewMark("parts/chapter.adoc", 7)
    );

    private static final String GIT_DIRECTORY = ".git";

    private static final GitProgram GIT = IsolatedAccount.configured().git();

    @Test
    void findsNothingInAnImageMatchingTheLastCommit(@TempDir Path root) {
        committed(root, IMAGE);
        assertEquals(PictureChanges.NONE, changes(root, Set.of(), IMAGE));
    }

    @Test
    void namesTheCommittedObjectOfAChangedImageAndCarriesItsBytes(@TempDir Path root) {
        committed(root, IMAGE);
        written(root, IMAGE, CHANGED);
        String object = objectOf(root, IMAGE);
        PictureChanges found = changes(root, Set.of(), IMAGE);
        assertEquals(List.of(new PictureChange(IMAGE, Optional.of(object), USES)), found.changes());
        assertEquals(Set.of(object), found.blobs().keySet());
        assertArrayEquals(COMMITTED, Base64.getDecoder().decode(found.blobs().get(object)));
    }

    @Test
    void comparesAnImageOfAProjectBelowTheTopOfTheRepository(@TempDir Path root) {
        committed(root, "docs/" + IMAGE);
        assertEquals(PictureChanges.NONE, changes(root.resolve("docs"), Set.of(), IMAGE));
        written(root, "docs/" + IMAGE, CHANGED);
        String object = objectOf(root, "docs/" + IMAGE);
        assertEquals(
            List.of(new PictureChange(IMAGE, Optional.of(object), USES)),
            changes(root.resolve("docs"), Set.of(), IMAGE).changes()
        );
    }

    @Test
    void leavesOutTheBytesOfAnObjectTheHostHolds(@TempDir Path root) {
        committed(root, IMAGE);
        written(root, IMAGE, CHANGED);
        String object = objectOf(root, IMAGE);
        PictureChanges found = changes(root, Set.of(object), IMAGE);
        assertEquals(List.of(new PictureChange(IMAGE, Optional.of(object), USES)), found.changes());
        assertEquals(Map.of(), found.blobs());
    }

    @Test
    void carriesTheBytesOfOneObjectOnceForTwoImagesHoldingThem(@TempDir Path root) {
        committed(root, IMAGE);
        committed(root, OTHER);
        written(root, IMAGE, CHANGED);
        written(root, OTHER, CHANGED);
        PictureChanges found = changes(root, Set.of(), IMAGE, OTHER);
        assertEquals(List.of(IMAGE, OTHER), found.changes().stream().map(PictureChange::path).toList());
        assertEquals(1, found.blobs().size());
    }

    @Test
    void takesAnImageGitDoesNotTrackAsAdded(@TempDir Path root) {
        committed(root, IMAGE);
        written(root, OTHER, CHANGED);
        assertEquals(
            new PictureChanges(List.of(new PictureChange(OTHER, Optional.empty(), USES)), Map.of()),
            changes(root, Set.of(), IMAGE, OTHER)
        );
    }

    @Test
    void takesEveryImageAsAddedBeforeTheFirstCommit(@TempDir Path root) {
        IsolatedAccount.repositoryAt(root);
        written(root, IMAGE, COMMITTED);
        assertEquals(
            List.of(new PictureChange(IMAGE, Optional.empty(), USES)), changes(root, Set.of(), IMAGE).changes()
        );
    }

    @Test
    void readsAPathLiterallyRatherThanAsAPattern(@TempDir Path root) {
        String drafted = "images/[draft] *.png";
        committed(root, drafted);
        committed(root, "images/d plan.png");
        written(root, drafted, CHANGED);
        assertEquals(
            List.of(new PictureChange(drafted, Optional.of(objectOf(root, drafted)), USES)),
            changes(root, Set.of(), drafted).changes()
        );
    }

    @Test
    @SneakyThrows
    void leavesOutAnImageThatIsGoneOrThatALinkStandsIn(@TempDir Path root) {
        committed(root, IMAGE);
        committed(root, OTHER);
        Files.delete(root.resolve(IMAGE));
        Files.delete(root.resolve(OTHER));
        Files.createSymbolicLink(root.resolve(OTHER), root.resolve("README.adoc"));
        written(root, "README.adoc", CHANGED);
        assertEquals(PictureChanges.NONE, changes(root, Set.of(), IMAGE, OTHER));
    }

    @Test
    void findsNothingForNoImagesOrWhenGitCannotStart(@TempDir Path root) {
        committed(root, IMAGE);
        written(root, IMAGE, CHANGED);
        assertEquals(PictureChanges.NONE, new CommittedPictures(root, GIT).of(List.of(), Set.of()));
        GitProgram absent = new GitProgram(root.resolve("no-git").toString(), Map.of());
        assertEquals(
            PictureChanges.NONE,
            new CommittedPictures(root, absent).of(List.of(new PreviewPicture(IMAGE, USES)), Set.of())
        );
    }

    private static PictureChanges changes(Path root, Set<String> held, String... paths) {
        List<PreviewPicture> pictures = Stream.of(paths).map(path -> new PreviewPicture(path, USES)).toList();
        return new CommittedPictures(root, GIT).of(pictures, held);
    }

    private static String objectOf(Path root, String path) {
        return GIT.required(
            root, "Reading the committed object failed", List.of("rev-parse", "HEAD:" + path)
        ).output().strip();
    }

    private static void committed(Path root, String path) {
        if (!Files.isDirectory(root.resolve(GIT_DIRECTORY))) {
            IsolatedAccount.repositoryAt(root);
        }
        written(root, path, COMMITTED);
        GIT.required(root, "Staging failed", List.of("--literal-pathspecs", "add", "--", path));
        GIT.required(root, "Committing failed", List.of("commit", "--quiet", "--message", "Commit the image"));
    }

    @SneakyThrows
    private static void written(Path root, String path, byte[] bytes) {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.write(file, bytes);
    }
}
