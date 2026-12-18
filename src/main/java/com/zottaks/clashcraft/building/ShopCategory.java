package com.zottaks.clashcraft.building;

import net.minecraft.network.chat.Component;

public enum ShopCategory {
    ALL("all"),
    RESOURCES("resources"),
    ARMY("army"),
    HEROES("heroes"),
    DEFENSE("defense"),
    SKINS("skins");

    private final String id;

    ShopCategory(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    public Component getDisplayName() {
        return Component.translatable("gui.clashcraft.shop.cat." + id);
    }
}
