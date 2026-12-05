package eu.ciechanowiec.adocent.rule.source;

import com.dylibso.chicory.compiler.MachineFactoryCompiler;
import com.dylibso.chicory.runtime.ImportValues;
import com.dylibso.chicory.runtime.Instance;
import com.dylibso.chicory.runtime.Machine;
import com.dylibso.chicory.runtime.Memory;
import com.dylibso.chicory.wasi.WasiOptions;
import com.dylibso.chicory.wasi.WasiPreview1;
import com.dylibso.chicory.wasm.ChicoryException;
import com.dylibso.chicory.wasm.Parser;
import com.dylibso.chicory.wasm.WasmModule;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.airness.Justification;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * The JPEG 2000 decoder adocent carries: OpenJPEG compiled to WebAssembly and run inside the process.
 *
 * <p>Decoding runs as WebAssembly rather than as a native library, so it needs nothing installed on the
 * host and behaves the same on every platform, and a picture that drives the decoder wrong reaches
 * nothing outside the memory the module was given. The module sees no file, no environment and no clock
 * the process does not hand it, and what it would print is discarded.
 *
 * <p>The module is verified against the digest it was built with, as the recognition models are, and is
 * translated into Java bytecode once per process. Every picture is decoded by an instance of its own,
 * so the memory a large picture took is released with it, and pictures decode side by side.
 *
 * <p>{@code src/main/wasm/build.sh} builds the module and prints the digest written below.
 */
final class OpenJpegModule {

    private static final String RESOURCE = "/wasm/openjpeg.wasm";

    private static final String DIGEST = "7f8e35c7f4ffe13ec1f2182860002f32453862a5e2e196eae549a54d37f5bf3e";

    private static final String ALLOCATE = "malloc";

    private static final String DECODE = "jpeg2000_decode";

    private static final int HEADER = 16;

    private static final int INT = 4;

    @SuppressWarnings("AirnessStaticStateIsBounded")
    @Justification("Keyed by the one resource the module is read from, so it holds one entry per process")
    private static final Map<String, OpenJpegModule> LOADED = new ConcurrentHashMap<>();

    private final WasmModule module;

    private final Function<Instance, Machine> machine;

    private OpenJpegModule(WasmModule module) {
        this.module = module;
        this.machine = MachineFactoryCompiler.compile(module);
    }

    /**
     * Gives the decoder this JAR carries, reading and verifying it on the first call.
     *
     * @return the decoder
     * @throws FailedRunException when the module is missing or differs from the one adocent was built with
     */
    static OpenJpegModule installed() {
        return LOADED.computeIfAbsent(RESOURCE, resource -> read(resource, DIGEST));
    }

    /**
     * Decodes one picture stored as JPEG 2000.
     *
     * @param data a JP2 file or a J2K codestream
     * @return the picture
     * @throws IOException when the data holds no picture the decoder can decode within its memory
     */
    Jpeg2000Picture decoded(byte[] data) throws IOException {
        WasiOptions silenced = WasiOptions.builder()
            .withStdout(OutputStream.nullOutputStream())
            .withStderr(OutputStream.nullOutputStream())
            .build();
        try (WasiPreview1 system = WasiPreview1.builder().withOptions(silenced).build()) {
            return this.decoded(this.instance(system), data);
        } catch (ChicoryException exception) {
            throw new IOException("The JPEG 2000 decoder stopped on a picture it could not decode", exception);
        }
    }

    private Jpeg2000Picture decoded(Instance instance, byte[] data) throws IOException {
        Memory memory = instance.memory();
        int input = located(
            instance.export(ALLOCATE).apply(data.length)[0],
            "A JPEG 2000 picture of %d bytes does not fit the decoder".formatted(data.length)
        );
        memory.write(input, data);
        int answer = located(
            instance.export(DECODE).apply(input, data.length)[0],
            "The JPEG 2000 decoder ran out of memory before it could answer"
        );
        Optional<Jpeg2000Picture> picture = Jpeg2000Picture.read(
            place -> memory.readInt(answer + place * INT), length -> memory.readBytes(answer + HEADER, length)
        );
        return picture.orElseThrow(() -> new IOException("The data holds no JPEG 2000 picture the decoder can read"));
    }

    private Instance instance(WasiPreview1 system) {
        return Instance.builder(this.module)
            .withImportValues(ImportValues.builder().addFunction(system.toHostFunctions()).build())
            .withMachineFactory(this.machine)
            .build();
    }

    /**
     * Reads a module and verifies it before it is translated.
     *
     * @param resource the resource the module is read from
     * @param expected the digest the module was built with
     * @return the decoder
     * @throws FailedRunException when the resource is missing or its digest differs from the one expected
     */
    static OpenJpegModule read(String resource, String expected) {
        byte[] bytes = bytes(resource);
        String digest = digest(bytes);
        if (!expected.equals(digest)) {
            throw new FailedRunException(
                "The JPEG 2000 decoder %s has the digest %s rather than %s".formatted(resource, digest, expected)
            );
        }
        return new OpenJpegModule(Parser.parse(bytes));
    }

    /**
     * Takes an address the module answered, where the address zero is the module's way of answering that
     * it had no memory left to give.
     *
     * @param address the address
     * @param missing what to say when there is none
     * @return the address
     * @throws IOException when the address is zero
     */
    static int located(long address, String missing) throws IOException {
        if (address == 0) {
            throw new IOException(missing);
        }
        return (int) address;
    }

    private static byte[] bytes(String resource) {
        try (InputStream stream = OpenJpegModule.class.getResourceAsStream(resource)) {
            return Optional.ofNullable(stream).map(OpenJpegModule::content).orElseThrow(() -> missing(resource));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static byte[] content(InputStream stream) {
        try {
            return stream.readAllBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static FailedRunException missing(String resource) {
        return new FailedRunException("The JPEG 2000 decoder %s is missing".formatted(resource));
    }

    private static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new FailedRunException("Verifying the JPEG 2000 decoder needs SHA-256", exception);
        }
    }
}
