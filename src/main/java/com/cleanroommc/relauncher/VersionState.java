package com.cleanroommc.relauncher;

import net.minecraft.launchwrapper.Launch;

import java.io.File;

/**
 * Compares the Cleanroom version the instance would launch with against the version the
 * configuration pins as its target.
 *
 * <p>Both values come from local metadata only, so the decision can be taken before the game boots
 * without any network access. An unreadable pin needs attention. Online and cached installations
 * have no pin, so running Cleanroom is sufficient.
 */
final class VersionState {

    final String installed;
    final String target;
    private final boolean pinned;

    static VersionState read() {
        return new VersionState(installedVersion(), Config.useLocalPack, Config.localPackPath);
    }

    VersionState(String installed, boolean useLocalPack, String localPackPath) {
        this.installed = installed;
        pinned = useLocalPack && !localPackPath.isEmpty();
        target = pinned ? CleanroomVersionParser.readVersionFromLocalMMCPack(localPackPath) : null;
    }

    /**
     * Cleanroom version currently installed for this instance, or {@code null} when it cannot be
     * determined. MultiMC-style instances keep their launch metadata next to the game directory,
     * everything else goes through the pack cached by the relauncher.
     */
    private static String installedVersion() {
        try {
            String fromInstance = installedVersionFromInstance();
            if (fromInstance != null) {
                return fromInstance;
            }
            return CleanroomVersionParser.readCachedVersion();
        } catch (Exception e) {
            Relauncher.LOGGER.warn("Unable to determine the installed Cleanroom version", e);
            return null;
        }
    }

    private static String installedVersionFromInstance() {
        File instance = Launch.minecraftHome.getParentFile();
        if (instance == null) {
            return null;
        }
        File packJson = new File(instance, "mmc-pack.json");
        if (!packJson.isFile()) {
            return null;
        }
        return CleanroomVersionParser.readVersionFromMMCPackJson(packJson);
    }

    /**
     * Whether the installed Cleanroom differs from the pinned target. Downgrades count as outdated
     * as well, because the pack author's pin is authoritative for the instance.
     */
    boolean isOutdated() {
        return pinned && (target == null || target.isEmpty() || !target.equals(installed));
    }
}
