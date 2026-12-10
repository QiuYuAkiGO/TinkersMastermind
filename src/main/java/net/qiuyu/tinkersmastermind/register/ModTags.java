package net.qiuyu.tinkersmastermind.register;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.qiuyu.tinkersmastermind.TinkersMastermind;

public class ModTags {
    public static class Items {
        public static final TagKey<Item> FORGING_HAMMERS = tag("forging_hammers");
        /** 双手武器: 拿在主手时副手不能用, 副手的物品不显示, 见 combat.TwoHanded */
        public static final TagKey<Item> TWO_HANDED = tag("two_handed");

        private static TagKey<Item> tag(String name) {
            return TagKey.create(Registries.ITEM, new ResourceLocation(TinkersMastermind.MOD_ID, name));
        }
    }
}
