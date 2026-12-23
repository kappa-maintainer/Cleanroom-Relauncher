package com.cleanroommc.relauncher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.cleanroommc.relauncher.ShowConfigMode.*;
import static org.junit.jupiter.api.Assertions.*;

class RelauncherTest {
    private static final String INSTALLED = "0.6.13-alpha";
    private static final ClassLoader FORGE = new ClassLoader(null) {};
    private static final ClassLoader CLEANROOM = RelauncherTest.class.getClassLoader();

    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void waitsForChildExitAndRestoresInterruptStatus(int interruptions) {
        // Simulate waitFor() on the test thread without launching a child process.
        class Child extends Process {
            int waits;

            @Override
            public int waitFor() throws InterruptedException {
                assertFalse(Thread.currentThread().isInterrupted(), "Interrupt restored before child exit");
                if (++waits <= interruptions) throw new InterruptedException();
                return 0;
            }

            @Override public OutputStream getOutputStream() { throw new AssertionError(); }
            @Override public InputStream getInputStream() { throw new AssertionError(); }
            @Override public InputStream getErrorStream() { throw new AssertionError(); }
            @Override public int exitValue() { throw new AssertionError("Polled the child"); }
            @Override public void destroy() { throw new AssertionError("Stopped the child"); }
        }

        Child child = new Child();
        try {
            Relauncher.waitForExit(child);
            assertEquals(interruptions + 1, child.waits);
            assertEquals(interruptions > 0, Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted(); // Keep the test worker clean.
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"org.prismlauncher.EntryPoint", "org.multimc.EntryPoint", "org.polymc.EntryPoint"})
    void wrapperCommandIsTheSameBeforeAndAfterInstallation(String entry) {
        boolean mmc = Relauncher.isMMCLike(entry);
        assertTrue(mmc);
        boolean firstLaunch = Relauncher.isRunningCleanroom(mmc, entry, FORGE);
        boolean secondLaunch = Relauncher.isRunningCleanroom(mmc, entry, CLEANROOM);
        assertTrue(Relauncher.shouldShowConfig(WHEN_OUTDATED, firstLaunch, new VersionState("14.23.5.2864", false, "")));
        assertFalse(Relauncher.shouldShowConfig(WHEN_OUTDATED, secondLaunch, new VersionState(INSTALLED, false, "")));
    }

    @Test
    void directLaunchKeepsUsingItsMainClass() {
        assertFalse(Relauncher.isRunningCleanroom(false, "net.minecraft.launchwrapper.Launch --version 1.12.2", CLEANROOM));
        assertTrue(Relauncher.isRunningCleanroom(false, "top.outlands.foundation.boot.Foundation --version 1.12.2", FORGE));
        assertTrue(Relauncher.isRunningCleanroom(false, null, CLEANROOM));
        assertFalse(Relauncher.isRunningCleanroom(false, "", FORGE));
    }

    @Test
    void onlineAndCachedPacksHaveNoPin() {
        assertFalse(Relauncher.shouldShowConfig(WHEN_OUTDATED, true, new VersionState(INSTALLED, false, "old.zip")));
        assertFalse(Relauncher.shouldShowConfig(WHEN_OUTDATED, true, new VersionState(null, true, "")));
    }

    @Test
    void localPackMustBeReadableAndMatchTheInstalledVersion(@TempDir Path dir) throws IOException {
        Path pack = dir.resolve("cleanroom.zip");
        String path = pack.toString();
        assertTrue(Relauncher.shouldShowConfig(WHEN_OUTDATED, true, new VersionState(INSTALLED, true, path)));
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(pack))) {
            zip.putNextEntry(new ZipEntry("mmc-pack.json"));
            String json = "{\"components\":[{\"uid\":\"net.minecraftforge\",\"version\":\"" + INSTALLED + "\"}]}";
            zip.write(json.getBytes(StandardCharsets.UTF_8));
        }
        VersionState matching = new VersionState(INSTALLED, true, path);
        assertFalse(Relauncher.shouldShowConfig(WHEN_OUTDATED, true, matching));
        assertTrue(Relauncher.shouldShowConfig(WHEN_OUTDATED, false, matching));
        assertTrue(Relauncher.shouldShowConfig(WHEN_OUTDATED, true, new VersionState(null, true, path)));
        assertTrue(Relauncher.shouldShowConfig(WHEN_OUTDATED, true, new VersionState("0.6.12-alpha", true, path)));
        assertTrue(Relauncher.shouldShowConfig(WHEN_OUTDATED, true, new VersionState("0.6.14-alpha", true, path)));
    }

    @Test
    void explicitModesOverrideAutomaticDetection() {
        VersionState unpinned = new VersionState(INSTALLED, false, "");
        assertTrue(Relauncher.shouldShowConfig(ALWAYS, true, unpinned));
        assertFalse(Relauncher.shouldShowConfig(NEVER, false, unpinned));
    }
}
