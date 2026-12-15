package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public final class ClashCraftKeyMappings {
    public static final String CATEGORY = "key.categories.clashcraft";

    public static final KeyMapping TOGGLE_RTS = new KeyMapping(
            "key.clashcraft.toggle_rts",
            KeyConflictContext.UNIVERSAL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F8,
            CATEGORY
    );

    private ClashCraftKeyMappings() {
    }
}
