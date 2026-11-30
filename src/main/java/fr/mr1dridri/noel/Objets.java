package fr.mr1dridri.noel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/** Objets de Noël : chocolat chaud (aussi craftable, voir data/noelmod/recipe) et chaussette de Noël. */
public final class Objets {
    private Objets() {}

    /** Même définition que le résultat de data/noelmod/recipe/chocolat_chaud.json. */
    public static final String CHOCOLAT_JSON = """
            {"id":"minecraft:mushroom_stew","count":1,"components":{
              "minecraft:custom_name":{"text":"☕ Chocolat chaud","color":"gold","italic":false},
              "minecraft:lore":[{"text":"Réchauffe le cœur et le corps.","color":"gray","italic":false},
                                {"text":"Régénération + Résistance","color":"blue","italic":false}],
              "minecraft:food":{"nutrition":6,"saturation":7.2,"can_always_eat":true},
              "minecraft:consumable":{"consume_seconds":1.6,"animation":"drink","sound":"minecraft:entity.generic.drink",
                "has_consume_particles":false,
                "on_consume_effects":[{"type":"minecraft:apply_effects","effects":[
                  {"id":"minecraft:regeneration","duration":200,"amplifier":0},
                  {"id":"minecraft:resistance","duration":1200,"amplifier":0}]}]},
              "minecraft:use_remainder":{"id":"minecraft:bowl","count":1},
              "minecraft:custom_data":{"noelmod":"chocolat_chaud"}}}""";

    public static ItemStack chocolatChaud(HolderLookup.Provider registres, int n) {
        JsonObject json = JsonParser.parseString(CHOCOLAT_JSON).getAsJsonObject();
        ItemStack s = ItemStack.CODEC.parse(registres.createSerializationContext(JsonOps.INSTANCE), json)
                .resultOrPartial(err -> NoelMod.LOGGER.error("[NoelMod] chocolat chaud invalide : {}", err))
                .orElse(new ItemStack(Items.MUSHROOM_STEW));
        s.setCount(n);
        return s;
    }

    public static final String TAG_CHAUSSETTE = "noelmod_chaussette";

    public static ItemStack chaussette() {
        ItemStack s = new ItemStack(Items.BANNER.red());
        s.set(DataComponents.CUSTOM_NAME, Component.literal("§c🧦 Chaussette de Noël").withStyle(Style.EMPTY.withItalic(false)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("§7Accroche-la près de ta cheminée...").withStyle(Style.EMPTY.withItalic(false)),
                Component.literal("§7Le §e25 décembre§7, clic droit dessus !").withStyle(Style.EMPTY.withItalic(false)))));
        CompoundTag t = new CompoundTag();
        t.putBoolean(TAG_CHAUSSETTE, true);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
        return s;
    }

    public static boolean estChaussette(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getBoolean(TAG_CHAUSSETTE).orElse(false);
    }
}
