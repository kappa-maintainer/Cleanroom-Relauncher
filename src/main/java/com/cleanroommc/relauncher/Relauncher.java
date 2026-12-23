package com.cleanroommc.relauncher;

import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.ExitWrapper;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import javax.swing.UIManager;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@IFMLLoadingPlugin.MCVersion("1.12.2")
public class Relauncher implements IFMLLoadingPlugin {

    public static final File workingDir = new File(Launch.minecraftHome, "relauncher");
    public static final Logger LOGGER = LogManager.getLogger("cleanroom_relauncher");
    static final Object o = new Object();

    /** Main class of a Cleanroom launch, as declared by the {@code net.minecraftforge} patch. */
    static final String CLEANROOM_MAIN_CLASS = "top.outlands.foundation.boot.Foundation";
    private static final String CLEANROOM_VERSION_CLASS = "com.cleanroommc.common.CleanroomVersion";

    public Relauncher() throws Throwable {
        StackTraceElement[] stacks = Thread.currentThread().getStackTrace();
        if (isServer(stacks)) return;

        boolean mmcLike = isMMCLike(stacks[stacks.length - 1].getClassName());
        boolean cleanroom = isRunningCleanroom(mmcLike, System.getProperty("sun.java.command"),
                Relauncher.class.getClassLoader());

        if (!workingDir.exists()) {
            workingDir.mkdirs();
        }
        LOGGER.info("Checking config");
        Config.syncConfig();

        VersionState versions = VersionState.read();
        boolean showConfig = shouldShowConfig(Config.showConfigMode, cleanroom, versions);
        LOGGER.info("Startup decision: launcher={}, cleanroom={}, mode={}, showConfig={}, installed={}, target={}",
                mmcLike ? "mmc" : "other", cleanroom, Config.showConfigMode, showConfig,
                versions.installed, versions.target);

        if (mmcLike) {
            // MultiMC-style launchers own the launch metadata, so installing the pack into the
            // instance is the only action available; there is nothing to relaunch here.
            if (showConfig) {
                applyLookAndFeel();
                MMCInstaller.showGUI();
                ExitWrapper.exit(0);
            }
            return;
        }

        if (cleanroom) {
            // This JVM was started by the relaunch below, which already applied the pack. Running
            // the workflow again would relaunch forever, so the config GUI is never shown here.
            LOGGER.info("Already running Cleanroom, no relaunch needed");
            return;
        }

        // Everything below runs under Forge, i.e. before the switch to Cleanroom.
        if (showConfig || !canRelaunchSilently()) {
            if (!showConfig) {
                LOGGER.warn("Config GUI is disabled but the relaunch settings are incomplete; showing the config GUI instead");
            }
            applyLookAndFeel();
            Initializer.InitJavaAndArg();
        } else {
            LOGGER.info("Config GUI is disabled; relaunching with the existing settings");
        }

        Initializer.hideWindow();
        List<String> args = ArgumentGetter.getLaunchArgs();
        ProcessBuilder relaunch = new ProcessBuilder(args);
        try {
            Process p = relaunch.directory(Launch.minecraftHome).inheritIO().start();
            Config.save();
            Runtime.getRuntime().addShutdownHook(new Thread(p::destroy));
            // With inheritIO(), the game uses the parent JVM's stdin, stdout and stderr directly.
            // No output needs forwarding, so just wait for the game to exit.
            waitForExit(p);
        } catch (IOException e) {
            LOGGER.info("Launch failed: ", e);
            ExitWrapper.exit(1);
        }

        ExitWrapper.exit(0);
    }

    static void waitForExit(Process child) {
        boolean interrupted = false;
        try {
            while (true) {
                try {
                    child.waitFor();
                    return;
                } catch (InterruptedException e) {
                    // Returning now would trigger the parent's shutdown hook and stop the game.
                    // Defer restoring the interrupt flag so the next waitFor() can block.
                    interrupted = true;
                }
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    static boolean shouldShowConfig(ShowConfigMode mode, boolean cleanroom, VersionState versions) {
        switch (mode) {
            case ALWAYS:
                return true;
            case NEVER:
                return false;
            case WHEN_OUTDATED:
            default:
                return !cleanroom || versions.isOutdated();
        }
    }

    /** Whether relaunching is possible without asking the user for Java settings first. */
    private static boolean canRelaunchSilently() {
        return !Config.javaPath.isEmpty() && !Config.classPath.isEmpty();
    }

    private static void applyLookAndFeel() throws Exception {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
    }

    static boolean isMMCLike(String entry) {
        return entry.startsWith("org.prismlauncher") || entry.startsWith("org.multimc") || entry.startsWith("org.polymc");
    }

    /**
     * MMC launches the game inside its own JVM, so sun.java.command names the launcher on both
     * Forge and Cleanroom. Check the running loader for Cleanroom's marker without initializing it.
     */
    static boolean isRunningCleanroom(boolean mmcLike, String command, ClassLoader loader) {
        if (!mmcLike && command != null && !command.trim().isEmpty()) {
            String trimmed = command.trim();
            int space = trimmed.indexOf(' ');
            return CLEANROOM_MAIN_CLASS.equals(space < 0 ? trimmed : trimmed.substring(0, space));
        }
        try {
            Class.forName(CLEANROOM_VERSION_CLASS, false, loader);
            return true;
        } catch (ClassNotFoundException | UnsupportedClassVersionError e) {
            return false;
        }
    }

    private static boolean isServer(StackTraceElement[] stack) {
        for (StackTraceElement e : stack) {
            if (e.getClassName().equals("net.minecraftforge.fml.relauncher.ServerLaunchWrapper")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String[] getASMTransformerClass() {
        return null;
    }

    @Override
    public String getModContainerClass() {
        return "com.cleanroommc.relauncher.RelauncherModContainer";
    }

    @Nullable
    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {

    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }

}
