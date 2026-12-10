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
        add(ModEffects.STAGGER.get(),"Stagger");
        add("effect.tinkersmastermind.stagger.description","Can't use items (raise a shield, draw a bow, eat or drink, Tinkers' right-click abilities) or weapon special skills (charged attacks, combo branches). Normal attacks and movement are unaffected.");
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
        // 蓄力攻击 (武器自带的词条)
        add("modifier.tinkersmastermind.cleaver_charge", "Charged Cleave");
        add("modifier.tinkersmastermind.cleaver_charge.flavor", "Wind up, then split it in two.");
        add("modifier.tinkersmastermind.cleaver_charge.description", "Sneak and hold attack to charge, release to cleave. Damage grows from 1x up to 1.5x the longer you charge, and a full charge takes as long as one and a half attacks (follows attack speed); a quick click hits like a normal attack. Releasing right as it fills counts as a critical hit; after that the charge slowly drops, so time it.");
        add("modifier.tinkersmastermind.cleaver_guard", "Blade Guard");
        add("modifier.tinkersmastermind.cleaver_guard.flavor", "A blade this broad is a shield.");
        add("modifier.tinkersmastermind.cleaver_guard.description", "Sneak and hold use to guard with the flat of the blade, blocking attacks from the front (you can stop sneaking once it is up; release use to lower it). Each hit blocks up to the cleaver's block amount (10 base), and blocked damage drains shield points; the cleaver holds 40, more than a normal shield. When they run out, the guard breaks and the cleaver goes on a 5-second cooldown. With a shield in the off hand, use raises the shield as usual.");
        add("modifier.tinkersmastermind.axe_charge", "Guarded Chop");
        add("modifier.tinkersmastermind.axe_charge.flavor", "An axe hiding behind a shield.");
        add("modifier.tinkersmastermind.axe_charge.description", "With a shield in the off hand, sneak and hold attack to charge, release to chop for 1x up to 1.75x damage; the charge slowly drops once full. Hitting a blocking player puts their shield on cooldown, longer the fuller the charge (up to 10 seconds).");
        add("modifier.tinkersmastermind.sledge_whirl", "Hammer Whirl");
        add("modifier.tinkersmastermind.sledge_whirl.flavor", "Once it spins, it does not stop.");
        add("modifier.tinkersmastermind.sledge_whirl.description", "Sneak and hold attack to charge, release to swing the hammer in a full circle, hitting every enemy within 3 blocks and knocking them away. A full charge takes as long as one and a half attacks (follows attack speed) and deals 1.5x damage; releasing early is weakened like attacking before the cooldown is ready, and the charge slowly drops once full. You can't charge again until the spin finishes (0.6 seconds).");
        add("modifier.tinkersmastermind.broad_axe_whirl", "Whirlwind Cleave");
        add("modifier.tinkersmastermind.broad_axe_whirl.flavor", "Whirlwind cleave!");
        add("modifier.tinkersmastermind.broad_axe_whirl.description", "Hold use to charge (slows you down), release to spin in a full circle, hitting every enemy within 3 blocks and knocking them away. A full charge takes as long as one attack (follows attack speed) and deals 1.5x damage; releasing early is weakened like attacking before the cooldown is ready, and the charge slowly drops once full. You can't charge again until the spin finishes (0.6 seconds). The broad axe is two-handed: your off hand can't be used, so you can't raise a shield, and holding one doesn't stop the charge.");
        add("modifier.tinkersmastermind.katana_iai", "Iai");
        add("modifier.tinkersmastermind.katana_iai.flavor", "Decided before the blade leaves the sheath.");
        add("modifier.tinkersmastermind.katana_iai.description", "Hold use to charge (slows you down). Once fully charged, release to draw and sweep through every enemy up to 5 blocks ahead and 2 blocks to either side for 2x damage; hitting a blocking player puts their shield on cooldown for 10 seconds. Sneak at the moment you release for a dashing draw instead: you lunge 3 blocks forward (stopping just short of an enemy in the way), then sweep a 240° arc in front of where you land (same 5-block reach and 2 blocks to either side), with the same damage and shield cooldown. Releasing early sheathes the blade without striking. With a shield in the off hand, use raises the shield instead. A draw that hits (either kind) stores 2 qi in this katana; see Sword Wave.");
        add("modifier.tinkersmastermind.katana_qi", "Sword Wave");
        add("modifier.tinkersmastermind.katana_qi.flavor", "The edge arrives before the blade does.");
        add("modifier.tinkersmastermind.katana_qi.description", "Sneak and hold attack to raise the blade. Once fully charged (as long as one and a half attacks, follows attack speed), release to cut downward and send a vertical sword wave 16 blocks straight ahead. It only deals damage when it touches an enemy (1.5x, counted as a critical hit), passes through enemies (hitting each one once) and breaks up on blocks. A full charge never drops, so you can release whenever you like. Releasing before it is full sends no wave and makes a plain forward cut instead, just like releasing the cleaver early: the longer you charge, the harder it hits, and releasing early takes the attack cooldown penalty, so a quick click deals only about a fifth. That cut counts as a normal attack and costs no qi. Switching weapons while the wave is in flight makes it vanish. Each wave costs 3 qi: this katana stores 1 qi when a normal attack hits an enemy and 2 when a draw hits, holding up to 3 (the row of segments under the durability bar). With fewer than 3, sneak-attacking is just a normal attack; releasing a wave spends all 3 whether it hits or not, and wave hits store no qi. With an empty off hand you lift the blade overhead in both hands and cut straight down.");
        add("tooltip.tinkersmastermind.qi", "Qi: %s / %s");
        add("modifier.tinkersmastermind.sword_flourish", "Flourish");
        add("modifier.tinkersmastermind.sword_flourish.flavor", "Land the chop, then twirl the blade for good measure.");
        add("modifier.tinkersmastermind.sword_flourish.description", "Attack right after a jump attack (within the combo window) to chop and then spin the blade in a flourish: the chop deals light attack damage, and halfway through the spin the flourish hits every other enemy within 2.5 blocks for half damage. After a flourish your attack cooldown is 20% shorter. Also works with a shield or anything else in the off hand.");
        add("modifier.tinkersmastermind.vein_hammer_slam", "Knock and Slam");
        add("modifier.tinkersmastermind.vein_hammer_slam.flavor", "A tap to say hello, a slam to say goodbye.");
        add("modifier.tinkersmastermind.vein_hammer_slam.description", "Jump attack right after a normal attack (within the combo window) to knock the target on the head and then slam the hammer down: the knock deals 0.67x jump attack damage, gives Slowness V (75% slower) for 0.75 seconds, and breaks a raised shield outright, like an axe (the blocker is still slowed); the slam hits the same target again for 1x damage. Also works with a shield or anything else in the off hand.");
        add("modifier.tinkersmastermind.halberd_thrust", "Follow-through Thrust");
        add("modifier.tinkersmastermind.halberd_thrust.flavor", "Where the swing ends, the point carries on.");
        add("modifier.tinkersmastermind.halberd_thrust.description", "Sprint attack right after a normal attack (within the combo window) to thrust forward instead, dealing light attack damage. Against a raised shield it drains 0.75x its damage in shield points.");
        add("modifier.tinkersmastermind.halberd_whirl", "Halberd Whirl");
        add("modifier.tinkersmastermind.halberd_whirl.flavor", "One turn of the long haft clears every side.");
        add("modifier.tinkersmastermind.halberd_whirl.description", "Hold use to charge (slows you down), release to spin in a full circle, hitting every enemy within 4 blocks (the halberd's attack reach) and knocking them away. A full charge takes as long as one attack (follows attack speed) and deals 1.5x damage; releasing early is weakened like attacking before the cooldown is ready, and the charge slowly drops once full. You can't charge again until the spin finishes (0.6 seconds). The halberd is two-handed: your off hand can't be used, and holding a shield there doesn't stop the charge.");
        add("modifier.tinkersmastermind.kama_pull", "Hook");
        add("modifier.tinkersmastermind.kama_pull.flavor", "Come here, you.");
        add("modifier.tinkersmastermind.kama_pull.description", "Hold use to raise the kama. Once fully charged (0.6 seconds), release to fling it forward and yank it back, pulling every enemy up to 6 blocks ahead and 2 blocks to either side over to you. This deals no damage and doesn't reset your attack cooldown, so you can strike right away. Releasing early does nothing. With a shield or a Tinkers' weapon in the off hand, use raises the shield or attacks with the off hand instead; sneak and hold use to raise the kama.");
        add("modifier.tinkersmastermind.scythe_pull", "Reaper's Hook");
        add("modifier.tinkersmastermind.scythe_pull.flavor", "None escape the reach of the scythe.");
        add("modifier.tinkersmastermind.scythe_pull.description", "With no shield in the off hand, hold use to raise the scythe. Once fully charged (0.6 seconds), release to fling it forward and yank it back, pulling every enemy up to 7 blocks ahead and 2.5 blocks to either side over to you. This deals no damage and doesn't reset your attack cooldown, so you can strike right away. Releasing early does nothing.");
        add("modifier.tinkersmastermind.dagger_backstep", "Backstep");
        add("modifier.tinkersmastermind.dagger_backstep.flavor", "Strike, step back, strike again.");
        add("modifier.tinkersmastermind.dagger_backstep.description", "Use to hop one block back, up to 5 times in a row; after that, wait 3 seconds (pausing for 3 seconds also resets the count). With a shield in the off hand, use raises the shield; when dual wielding, use attacks with the off hand, so sneak and use to step back. Only works on the ground.");
        add("modifier.tinkersmastermind.shortbow_backstep", "Back Hop");
        add("modifier.tinkersmastermind.shortbow_backstep.flavor", "Make some room, then loose.");
        add("modifier.tinkersmastermind.shortbow_backstep.description", "Jump while sneaking to leap about 3 blocks backwards. 5 second cooldown.");
        add("modifier.tinkersmastermind.sword_pommel", "Pommel Strike");
        add("modifier.tinkersmastermind.sword_pommel.flavor", "The pommel is part of the sword too.");
        add("modifier.tinkersmastermind.sword_pommel.description", "With no shield in the off hand, hold use to take a stance (you keep your normal speed, also while charging). While in the stance, hold attack to charge, flipping the sword round to grip the blade and raising it overhead. Once fully charged (0.4 seconds), release to bring the pommel down on the enemy you are aiming at for normal attack damage and Slowness V (75% slower) for 0.75 seconds; a player blocking with a shield has it disabled for 5 seconds and is slowed too. Releasing early, or letting go of use while charging, does nothing. When holding a Tinkers' weapon in each hand, sneak and hold use to take the stance.");
        add("pack.tinkersmastermind.tool_traits", "Tinkers' Mastermind: built-in weapon moves");
        add("modifier.tinkersmastermind.poison_sparkle","Poison Sparkle");
        add("modifier.tinkersmastermind.poison_erosion","Poison Erosion");
        add("modifier.tinkersmastermind.heavy_poison","Heavy Poison");
        add("jei.tinkersmastermind.forging", "Forging");
        add("jei.tinkersmastermind.forging.temperature", "Temperature: %s-%s C");
        add("jei.tinkersmastermind.forging.byproduct", "Failure output");
    }

}
