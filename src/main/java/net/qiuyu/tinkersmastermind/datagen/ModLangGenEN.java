package net.qiuyu.tinkersmastermind.datagen;


import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.LanguageProvider;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.register.ModBlocks;
import net.qiuyu.tinkersmastermind.register.ModEffects;
import net.qiuyu.tinkersmastermind.register.ModItems;


public class ModLangGenEN extends LanguageProvider {
    public ModLangGenEN(PackOutput output, String locale) {
        super(output, TinkersMastermind.MOD_ID, locale);
    }

    @Override
    protected void addTranslations() {
        add(ModItems.ZOMBIE_IRON.get(), "Zombie Iron");
        add(ModBlocks.ZOMBIE_IRON_BLOCK.get(), "Zombie Iron Block");
        add(ModBlocks.JIMSONWEED_BLOCK.get(), "Jimsonweed Block");
        add(ModBlocks.FORGING_TABLE.get(), "Forging Table");
        add(ModBlocks.MODULAR_DISPLAY_FRAME.get(), "Modular Display Frame");
        add(ModItems.JIMSONWEED.get(), "Jimsonweed");
        add(ModItems.VOMIT.get(), "Vomit things");
        add(ModItems.INSOLE.get(), "Insole");
        add(ModItems.NETHER_FORTRESS_COMPASS.get(), "Nether Fortress Compass");
        add(ModEffects.POISON_RESIST.get(),"Poison Resistance");
        add(ModEffects.FOOT_CLEAN.get(),"Clean Feet");
        add(ModEffects.FOOT_ODOR.get(),"Feet Odor");
        add("modifier.tinkersmastermind.shield_breaking","Shield breaker");
        add("modifier.tinkersmastermind.smash","Smashing");
        add("modifier.tinkersmastermind.big_smashing","Big Smashing");
        add("modifier.tinkersmastermind.big_smashing.flavor","Shattered harder");
        add("modifier.tinkersmastermind.big_smashing.description","Projectiles break on hitting, applying the effect of the filled fluid in a much larger cloud.");
        add("modifier.tinkersmastermind.big_smashing.format","%s (%s)");
        add("modifier.tinkersmastermind.big_smashing.empty_to_swap","Cannot increase the capacity of big smashing unless empty");
        add("modifier.tinkersmastermind.stickin","Stick in");
        add("modifier.tinkersmastermind.insole.description","Remember to wash your feet.");
        add("fluid_type.tinkersmastermind.molten_zombie_iron", "Molten Zombie Iron");
        add("item.tinkersmastermind.molten_zombie_iron_bucket", "Molten Zombie Iron Bucket");
        add("fluid_type.tinkersmastermind.molten_jimsonweed", "Molten Jimsonweed");
        add("item.tinkersmastermind.molten_jimsonweed_bucket", "Molten Jimsonweed Bucket");
        add("itemGroup.tinkersmastermind.tab","Tinkers' Mastermind");
        add("modifier.tinkersmastermind.rotten","Rotten");
        add("modifier.tinkersmastermind.hungry","I'm Hungry");
        add("modifier.tinkersmastermind.bluster","Bluster");
        add("modifier.tinkersmastermind.feeding","feeding");
        add("modifier.tinkersmastermind.foot_odor","Feet Odor");
        add("modifier.tinkersmastermind.dumb", "Dumb");
        add("modifier.tinkersmastermind.dumb.flavor", "It does absolutely nothing.");
        add("modifier.tinkersmastermind.dumb.description", "Has no effect and only occupies one upgrade slot.");
        add("modifier.tinkersmastermind.poison_sparkle","Poison Sparkle");
        add("modifier.tinkersmastermind.poison_erosion","Poison Erosion");
        add("modifier.tinkersmastermind.heavy_poison","Heavy Poison");
        add("jei.tinkersmastermind.forging", "Forging");
        add("jei.tinkersmastermind.forging.temperature", "Temperature: %s-%s C");
        add("jei.tinkersmastermind.forging.byproduct", "Failure output");
    }

}
