package eu.ciechanowiec.adocent.standalone;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;

/**
 * Writes small archives shaped as adocent's is: entries of its own, libraries carried whole, and a
 * manifest naming the carried libraries on its class path.
 */
@UtilityClass
final class CarriedArchive {

    /**
     * Writes an archive holding one text resource per entry, with no manifest.
     *
     * @param archive   where the archive is written
     * @param resources the text of each entry, by entry name
     * @return the written archive
     */
    @SneakyThrows
    static Path withResources(Path archive, Map<String, String> resources) {
        try (OutputStream file = Files.newOutputStream(archive); JarOutputStream jar = new JarOutputStream(file)) {
            for (Map.Entry<String, String> resource : resources.entrySet()) {
                written(jar, resource.getKey(), resource.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return archive;
    }

    /**
     * Writes an archive whose manifest names the given class path and which carries the given entries.
     *
     * @param archive   where the archive is written
     * @param classPath the class path the manifest names, or nothing where the manifest names none
     * @param entries   the content of each entry, by entry name
     * @return the written archive
     */
    @SneakyThrows
    static Path withClassPath(Path archive, Optional<String> classPath, Map<String, byte[]> entries) {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        classPath.ifPresent(path -> manifest.getMainAttributes().put(Attributes.Name.CLASS_PATH, path));
        try (
            OutputStream file = Files.newOutputStream(archive);
            JarOutputStream jar = new JarOutputStream(file, manifest)
        ) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                written(jar, entry.getKey(), entry.getValue());
            }
        }
        return archive;
    }

    private static void written(JarOutputStream jar, String name, byte[] content) throws IOException {
        jar.putNextEntry(new JarEntry(name));
        jar.write(content);
        jar.closeEntry();
    }
}
