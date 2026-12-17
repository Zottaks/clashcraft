package com.zottaks.clashcraft.registry;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import com.zottaks.clashcraft.entity.ArcherGarrisonEntity;
import com.zottaks.clashcraft.entity.BarbarianEntity;
import com.zottaks.clashcraft.entity.GiantEntity;
import com.zottaks.clashcraft.entity.GoblinEntity;
import com.zottaks.clashcraft.entity.MortarShellEntity;
import com.zottaks.clashcraft.entity.VillageCitizenEntity;
import com.zottaks.clashcraft.entity.WizardGarrisonEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ClashCraftMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<BarbarianEntity>> BARBARIAN =
            ENTITIES.register("barbarian", () -> EntityType.Builder.of(BarbarianEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(16)
                    .build("barbarian"));

    public static final DeferredHolder<EntityType<?>, EntityType<GoblinEntity>> GOBLIN =
            ENTITIES.register("goblin", () -> EntityType.Builder.of(GoblinEntity::new, MobCategory.MONSTER)
                    .sized(0.48F, 1.38F)
                    .clientTrackingRange(16)
                    .build("goblin"));

    public static final DeferredHolder<EntityType<?>, EntityType<GiantEntity>> GIANT =
            ENTITIES.register("giant", () -> EntityType.Builder.of(GiantEntity::new, MobCategory.MONSTER)
                    .sized(0.95F, 2.75F)
                    .clientTrackingRange(16)
                    .build("giant"));

    public static final DeferredHolder<EntityType<?>, EntityType<ArcherGarrisonEntity>> ARCHER =
            ENTITIES.register("archer", () -> EntityType.Builder.of(ArcherGarrisonEntity::new, MobCategory.CREATURE)
                    .sized(0.55F, 1.75F)
                    .clientTrackingRange(16)
                    .build("archer"));

    public static final DeferredHolder<EntityType<?>, EntityType<WizardGarrisonEntity>> WIZARD_GARRISON =
            ENTITIES.register("wizard_garrison", () -> EntityType.Builder.of(WizardGarrisonEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.85F)
                    .clientTrackingRange(16)
                    .build("wizard_garrison"));

    public static final DeferredHolder<EntityType<?>, EntityType<VillageCitizenEntity>> VILLAGER =
            ENTITIES.register("villager", () -> EntityType.Builder.of(VillageCitizenEntity::new, MobCategory.CREATURE)
                    .sized(0.55F, 1.72F)
                    .clientTrackingRange(16)
                    .build("villager"));

    public static final DeferredHolder<EntityType<?>, EntityType<AlliedTroopEntity>> ALLIED_TROOP =
            ENTITIES.register("allied_troop", () -> EntityType.Builder.of(AlliedTroopEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.85F)
                    .clientTrackingRange(16)
                    .build("allied_troop"));

    public static final DeferredHolder<EntityType<?>, EntityType<MortarShellEntity>> MORTAR_SHELL =
            ENTITIES.register("mortar_shell", () -> EntityType.Builder.<MortarShellEntity>of(MortarShellEntity::new, MobCategory.MISC)
                    .sized(0.55F, 0.55F)
                    .clientTrackingRange(16)
                    .updateInterval(Integer.MAX_VALUE)
                    .build("mortar_shell"));

    private ModEntities() {
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BARBARIAN.get(), BarbarianEntity.createAttributes().build());
        event.put(GOBLIN.get(), GoblinEntity.createAttributes().build());
        event.put(GIANT.get(), GiantEntity.createAttributes().build());
        event.put(ARCHER.get(), ArcherGarrisonEntity.createAttributes().build());
        event.put(WIZARD_GARRISON.get(), WizardGarrisonEntity.createAttributes().build());
        event.put(VILLAGER.get(), VillageCitizenEntity.createAttributes().build());
        event.put(ALLIED_TROOP.get(), AlliedTroopEntity.createAttributes().build());
    }
}
