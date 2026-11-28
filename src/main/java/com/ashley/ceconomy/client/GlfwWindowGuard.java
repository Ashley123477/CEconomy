package com.ashley.ceconomy.client;

import com.ashley.ceconomy.main.CEconomyMain;
import net.neoforged.fml.loading.FMLPaths;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/** Repairs GLFW's Windows active-window lookup in the client's existing DLL. */
public final class GlfwWindowGuard {
    private static boolean installed;

    private GlfwWindowGuard() {}

    public static synchronized void install() {
        if (installed || !System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) return;
        String arch = System.getProperty("os.arch", "");
        if (!arch.equals("amd64") && !arch.equals("x86_64")) {
            CEconomyMain.LOGGER.warn("GLFW window guard is unavailable for Windows architecture {}", arch);
            return;
        }
        try (var resource = GlfwWindowGuard.class.getResourceAsStream("/assets/ceconomy/native/windows-x86_64/ceconomy_glfw_guard.dll")) {
            if (resource == null) throw new IOException("Bundled GLFW window guard is missing");
            byte[] library = resource.readAllBytes();
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(library));
            var directory = FMLPaths.GAMEDIR.get().resolve(".ceconomy/natives").resolve(hash);
            Files.createDirectories(directory);
            var target = directory.resolve("ceconomy_glfw_guard.dll");
            if (!Files.exists(target)) {
                var temporary = Files.createTempFile(directory, "guard-", ".tmp");
                try {
                    Files.write(temporary, library, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
                    try { Files.move(temporary, target); }
                    catch (FileAlreadyExistsException concurrentClient) { /* Verify the completed copy below. */ }
                } finally { Files.deleteIfExists(temporary); }
            }
            if (!MessageDigest.isEqual(library, Files.readAllBytes(target)))
                throw new IOException("Cached GLFW window guard does not match the bundled library");
            System.load(target.toAbsolutePath().toString());
            int result = installNative(GLFW.Functions.PollEvents);
            if (result != 0) throw new IOException("Native GLFW guard installation failed, status " + result);
            installed = true;
            CEconomyMain.LOGGER.info("GLFW window ownership guard installed in {}", GLFW.getLibrary().getName());
        } catch (Exception | LinkageError error) {
            CEconomyMain.LOGGER.error("Could not install GLFW window ownership guard; native crash protection is unavailable", error);
        }
    }

    private static native int installNative(long pollEventsAddress);
}
