package io.github.huvubb.dx12mod;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.win32.StdCallLibrary;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import net.minecraftforge.fml.loading.FMLConfig;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Loads the bundled Mesa D3D12 opengl32.dll driver before GLFW creates any OpenGL context.
 *
 * <p>In Forge 1.20.1, ModLauncher may load {@link Dx12MixinPlugin} in a different class loader
 * than transformed game classes. Process-wide state (the verified driver path) is synchronized
 * via system property {@value #DRIVER_PATH_PROPERTY} and re-validated against the loaded Windows
 * module handle so both class loaders observe consistent state.
 */
public final class Dx12Bootstrap {
    private static final String RESOURCE = "/natives/windows-x86_64/mesa-26.2.4/opengl32.dll";
    private static final String SHA256 = "5bae84a373e9b0bd732780b01533bc5e50ce3e0144a39836b8332201b89e9f42";
    private static final String DRIVER_PATH_PROPERTY = "dx12mod.driverPath";

    private static boolean prepared;
    private static boolean active;
    private static String renderer = "waiting for window";

    private Dx12Bootstrap() {}

    private interface Windows extends StdCallLibrary {
        Windows INSTANCE = Native.load("kernel32", Windows.class);
        Pointer GetModuleHandleW(WString name);
        int GetModuleFileNameW(Pointer module, char[] filename, int size);
    }

    /** Ensures installation using FML's game directory (or current working directory as fallback). */
    public static void ensureInstalled() {
        install(resolveGameDirectory());
    }

    private static Path resolveGameDirectory() {
        try {
            Path gameDir = FMLPaths.GAMEDIR.get();
            if (gameDir != null) {
                return gameDir;
            }
        } catch (Throwable ignored) {
            // Standalone tests run outside FML/ModLauncher.
        }
        return Path.of("").toAbsolutePath();
    }

    public static synchronized void install(Path gameDirectory) {
        if (Boolean.getBoolean("dx12.disable")) return;
        if (prepared) return;

        if (!System.getProperty("os.name").startsWith("Windows")
                || !System.getProperty("os.arch").equals("amd64")) {
            throw new IllegalStateException("DX12 requires 64-bit Java on Windows.");
        }

        try {
            Path directory = gameDirectory.toAbsolutePath().resolve(".dx12mod/mesa-26.2.4-" + SHA256.substring(0, 12));
            Files.createDirectories(directory);
            Path library = directory.resolve("opengl32.dll");

            // If an earlier class loader (e.g. Mixin plugin layer) already loaded this exact driver,
            // verify the loaded module handle in this class loader and sync local state.
            String alreadyLoadedPath = System.getProperty(DRIVER_PATH_PROPERTY);
            if (alreadyLoadedPath != null && Files.isRegularFile(library)) {
                Path previous = Path.of(alreadyLoadedPath);
                if (Files.isRegularFile(previous) && Files.isSameFile(previous, library)) {
                    checkLoadedModule(library, true);
                    System.setProperty("org.lwjgl.opengl.libname", library.toString());
                    prepared = true;
                    return;
                }
            }

            if (!Files.isRegularFile(library) || !hash(library).equals(SHA256)) {
                Path temporary = Files.createTempFile(directory, "opengl32-", ".tmp");
                try (InputStream input = Dx12Bootstrap.class.getResourceAsStream(RESOURCE)) {
                    if (input == null) throw new IOException("Bundled Mesa D3D12 driver is missing.");
                    Files.copy(input, temporary, StandardCopyOption.REPLACE_EXISTING);
                    if (!hash(temporary).equals(SHA256)) throw new IOException("Mesa D3D12 driver checksum mismatch.");
                    Files.move(temporary, library, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temporary);
                }
            }

            // GLFW loads by basename, so an earlier system driver would keep ownership of its context.
            checkLoadedModule(library, false);
            System.load(library.toString());
            checkLoadedModule(library, false);
            System.setProperty("org.lwjgl.opengl.libname", library.toString());
            System.setProperty(DRIVER_PATH_PROPERTY, library.toString());
            prepared = true;
            System.out.println("[DX12] Mesa D3D12 driver loaded: " + library);
        } catch (IOException | UnsatisfiedLinkError exception) {
            throw new IllegalStateException("DX12 driver could not start: " + exception.getMessage(), exception);
        }
    }

    /**
     * Checks whether an opengl32.dll module is already mapped into this process and ensures it is
     * the expected Mesa D3D12 driver.
     *
     * @param expected path to the verified Mesa D3D12 opengl32.dll
     * @param requireJna if true, JNA must be available; if false, missing JNA in an early
     *                   bootstrap layer defers verification to the game layer
     */
    private static void checkLoadedModule(Path expected, boolean requireJna) throws IOException {
        Path actual;
        try {
            actual = queryLoadedOpenGlModule();
        } catch (NoClassDefFoundError | UnsatisfiedLinkError e) {
            if (requireJna) {
                throw new IOException("JNA unavailable to verify loaded graphics driver.", e);
            }
            return;
        }
        if (actual == null) return;
        if (!Files.isSameFile(expected, actual)) {
            if (tryDisableForgeEarlyWindow()) {
                throw new IOException(
                        "Forge 1.20.1's early loading window (earlyWindowControl=true) loaded the system OpenGL driver ("
                                + actual
                                + ") before mods initialized. DX12 Mod has automatically set earlyWindowControl = false in config/fml.toml. "
                                + "Please restart Minecraft once to launch with DirectX 12.");
            }
            throw new IOException("Another mod or Forge early window loaded an OpenGL driver before DX12: "
                    + actual
                    + ". On Forge 1.20.1, make sure earlyWindowControl = false in config/fml.toml.");
        }
    }

    private static Path queryLoadedOpenGlModule() throws IOException {
        Pointer module = Windows.INSTANCE.GetModuleHandleW(new WString("opengl32.dll"));
        if (module == null) return null;
        char[] filename = new char[32768];
        int length = Windows.INSTANCE.GetModuleFileNameW(module, filename, filename.length);
        if (length == 0 || length >= filename.length) {
            throw new IOException("Cannot identify the loaded graphics driver.");
        }
        return Path.of(new String(filename, 0, length));
    }

    private static boolean tryDisableForgeEarlyWindow() {
        try {
            if (FMLConfig.getBoolConfigValue(FMLConfig.ConfigValue.EARLY_WINDOW_CONTROL)) {
                FMLConfig.updateConfig(FMLConfig.ConfigValue.EARLY_WINDOW_CONTROL, false);
                System.err.println("[DX12] Updated config/fml.toml: earlyWindowControl = false. Please restart Minecraft.");
                return true;
            }
        } catch (Throwable ignored) {
            // Outside FML or FMLConfig unavailable.
        }
        return false;
    }

    private static String hash(Path file) throws IOException {
        try (InputStream input = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            for (int size; (size = input.read(buffer)) != -1;) digest.update(buffer, 0, size);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static boolean isPreparedAcrossLoaders() {
        if (prepared) return true;
        String driverPath = System.getProperty(DRIVER_PATH_PROPERTY);
        if (driverPath == null) return false;
        try {
            Path expected = Path.of(driverPath);
            if (!Files.isRegularFile(expected)) return false;
            Path actual = queryLoadedOpenGlModule();
            if (actual != null && Files.isSameFile(expected, actual)) {
                prepared = true;
                return true;
            }
        } catch (Throwable ignored) {
            return false;
        }
        return false;
    }

    public static boolean isActive() {
        return active;
    }

    public static void verifyRenderer(String actualRenderer) {
        renderer = actualRenderer == null ? "unknown" : actualRenderer;
        if (Boolean.getBoolean("dx12.disable")) return;
        if (!isPreparedAcrossLoaders() || !renderer.toLowerCase(Locale.ROOT).contains("d3d12")) {
            throw new IllegalStateException("DX12 did not take over the game context. Actual renderer: " + renderer);
        }
        active = true;
        System.out.println("[DX12] ACTIVE: all game rendering and presentation use " + renderer);
    }

    public static String getStatusLine() {
        if (Boolean.getBoolean("dx12.disable")) return "Render backend: DX12 disabled";
        return active ? "Render backend: DirectX 12 (Mesa D3D12)" : "Render backend: DX12 awaiting context verification";
    }

    public static String getRendererLine() {
        return (active ? "DX12 device: " : "GL device: ") + renderer;
    }
}
