package com.cleanroommc.relauncher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArgumentGetterTest {
    private static final String LAUNCH = "net.minecraft.launchwrapper.Launch";

    @Test
    void pclFullscreenAtEndOfCommand() {
        String command = LAUNCH + " --gameDir D:\\Minecraft Instances\\1.20b"
                + " --tweakClass net.minecraftforge.fml.common.launcher.FMLTweaker"
                + " --height 600 --width 854 --fullscreen";
        assertEquals(Arrays.asList("--gameDir", "D:\\Minecraft Instances\\1.20b",
                "--tweakClass", "net.minecraftforge.fml.common.launcher.FMLTweaker",
                "--height", "600", "--width", "854", "--fullscreen", ""),
                ArgumentGetter.gameArgsForFml(command));
    }

    @Test
    void flagsCanAppearAloneOrBetweenOtherOptions() {
        assertEquals(Arrays.asList("--fullscreen", ""), ArgumentGetter.gameArgsForFml(LAUNCH + " --fullscreen"));
        List<String> args = ArgumentGetter.gameArgsForFml(LAUNCH + " --demo --fullscreen --width 854 --customFlag --height 600");
        assertEquals(Arrays.asList("--demo", "", "--fullscreen", "", "--width", "854",
                "--customFlag", "", "--height", "600"), args);
    }

    @Test
    void preservesRepeatedOptionsAndValuesContainingSpacesOrHyphens() {
        assertRoundTrip("--tweakClass", "first.Tweaker", "--tweakClass", "second.Tweaker",
                "--gameDir", "D:\\整合包 - Test\\My  Instance",
                "--userProperties", "{\"example\":[\"a=b c\"]}");
    }

    @Test
    void valuesStartingWithADashAreNotOptions() {
        assertEquals(Arrays.asList("--offset=-42", "--name=-example", "--width", "854"),
                ArgumentGetter.gameArgsForFml(LAUNCH + " --offset -42 --name -example --width 854"));
    }

    @Test
    void preservesInlineAndEmptyValues() {
        assertRoundTrip("--gameDir=D:\\My Pack", "--width=854", "--empty=");
        assertRoundTrip("--value", "", "--other", "");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {LAUNCH, "   "})
    void noGameOptions(String command) {
        assertTrue(ArgumentGetter.gameArgsForFml(command).isEmpty());
    }

    private static void assertRoundTrip(String... args) {
        String command = LAUNCH + " " + String.join(" ", args);
        assertEquals(Arrays.asList(args), ArgumentGetter.gameArgsForFml(command));
    }
}
