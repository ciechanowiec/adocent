package eu.ciechanowiec.adocent.host;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/*
 * A JAR an installer run is handed, which says what it is through the one library it carries.
 *
 * The installer unpacks the libraries a JAR carries under adocent-lib beside it, so the JAR a test
 * hands over is a real archive holding one such library, and the text of that library is the label a
 * test reads back: from the installed JAR, to tell which JAR was installed, and from the unpacked
 * directory, to tell that its libraries were unpacked beside it. The entry is written with a fixed
 * time, so the same label always gives the same bytes and the digest a release records of it.
 */
@UtilityClass
final class LabelledJar {

    /**
     * The path of the one library a labelled JAR carries, relative to the directory it is unpacked to.
     */
    static final String LIBRARY = "label.jar";

    private static final String CARRIED = "adocent-lib/" + LIBRARY;

    private static final long WRITTEN = 1_700_000_000_000L;

    /**
     * Gives the bytes of a JAR carrying one library whose text is the given label.
     *
     * @param label what the JAR says it is
     * @return the bytes of the JAR
     */
    static byte[] carrying(String label) {
        return archive(Optional.of(label));
    }

    /**
     * Gives the bytes of a JAR that carries no library, as one released before the libraries were
     * carried does not.
     *
     * @return the bytes of the JAR
     */
    static byte[] carryingNothing() {
        return archive(Optional.empty());
    }

    /**
     * Reads the label of an installed JAR.
     *
     * @param jar the JAR
     * @return the text of the library it carries
     */
    @SneakyThrows
    static String labelOf(Path jar) {
        try (
            ZipFile archive = new ZipFile(jar.toFile());
            InputStream library = archive.getInputStream(archive.getEntry(CARRIED))
        ) {
            return new String(library.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Gives the directory the libraries of the JAR installed for an account are unpacked to.
     *
     * @param sandbox the account
     * @return the directory beside the installed JAR
     */
    static Path librariesIn(InstallerSandbox sandbox) {
        return sandbox.binDirectory().resolve("adocent-lib");
    }

    /**
     * Reads which JAR is installed for an account, by the label it carries.
     *
     * @param sandbox the account
     * @return the label of the installed JAR
     */
    static String installedIn(InstallerSandbox sandbox) {
        return labelOf(sandbox.jar());
    }

    /**
     * Reads the label of the library unpacked beside the JAR installed for an account.
     *
     * @param sandbox the account
     * @return the text of the unpacked library
     */
    @SneakyThrows
    static String unpackedIn(InstallerSandbox sandbox) {
        return Files.readString(librariesIn(sandbox).resolve(LIBRARY));
    }

    @SneakyThrows
    private static byte[] archive(Optional<String> label) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream archive = new ZipOutputStream(bytes)) {
            ZipEntry manifest = new ZipEntry("META-INF/MANIFEST.MF");
            manifest.setTime(WRITTEN);
            archive.putNextEntry(manifest);
            archive.write("Manifest-Version: 1.0\n".getBytes(StandardCharsets.UTF_8));
            archive.closeEntry();
            if (label.isPresent()) {
                ZipEntry library = new ZipEntry(CARRIED);
                library.setTime(WRITTEN);
                archive.putNextEntry(library);
                archive.write(label.get().getBytes(StandardCharsets.UTF_8));
                archive.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
