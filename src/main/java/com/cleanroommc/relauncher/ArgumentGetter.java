package com.cleanroommc.relauncher;

import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraftforge.fml.ExitWrapper;

import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ArgumentGetter {
    public static List<String> getLaunchArgs() {
        URI vanillaJar = null;
        try {
            vanillaJar = new URI(Class.forName("net.minecraft.client.ClientBrandRetriever", false, LaunchClassLoader.class.getClassLoader()).getProtectionDomain().getCodeSource().getLocation().toString());
        } catch (ClassNotFoundException | URISyntaxException e) {
            Relauncher.LOGGER.error("Can't get vanilla jar, impossible to relaunch");
            ExitWrapper.exit(1);
        }
        Relauncher.LOGGER.info("Vanilla jar detected: {}", vanillaJar.getPath());
        List<String> result = new ArrayList<>();
        result.add(Config.javaPath);
        if (!Config.jvmArgs.isEmpty()) {
            result.addAll(Arrays.asList(Config.jvmArgs.split(" ")));
        }
        result.add("-cp");
        result.add(Config.classPath + new File(vanillaJar.getPath()));
        result.add(Relauncher.CLEANROOM_MAIN_CLASS);
        result.addAll(gameArgsForFml(System.getProperty("sun.java.command")));
        return result;
    }

    /**
     * The JVM joins the original arguments with spaces. Split at long options so paths with
     * spaces and values starting with a single dash stay intact.
     */
    static List<String> gameArgsForFml(String command) {
        List<String> args = new ArrayList<>();
        if (command == null) return args;

        for (String option : command.split(" (?=--\\S)")) {
            if (!option.startsWith("--")) continue; // Skip the launcher main class.
            String[] parts = option.split(" ", 2);
            if (parts[0].contains("=")) {
                args.add(option); // --key=value is one argument, even when the value contains spaces.
            } else if (parts.length == 2 && parts[1].startsWith("-")) {
                // FMLTweaker would otherwise mistake a negative value for the next option.
                args.add(parts[0] + "=" + parts[1]);
            } else {
                args.add(parts[0]);
                // FMLTweaker drops a trailing flag or consumes the next option without a value.
                args.add(parts.length == 2 ? parts[1] : "");
            }
        }
        return args;
    }
}
