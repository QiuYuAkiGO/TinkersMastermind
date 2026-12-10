package net.qiuyu.tinkersmastermind.datagen;


import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.LanguageProvider;
import net.qiuyu.tinkersmastermind.TinkersMastermind;
import net.qiuyu.tinkersmastermind.register.ModBlocks;
import net.qiuyu.tinkersmastermind.register.ModEffects;
import net.qiuyu.tinkersmastermind.register.ModItems;


public class ModLangGenCN extends LanguageProvider {
    public ModLangGenCN(PackOutput output, String locale) {
        super(output, TinkersMastermind.MOD_ID, locale);
    }

    @Override
    protected void addTranslations() {
        add(ModItems.ZOMBIE_IRON.get(), "僵尸铁");
        add(ModBlocks.ZOMBIE_IRON_BLOCK.get(), "僵尸铁块");
        add("material.tinkersmastermind.zombie_iron","僵尸铁");

        add(ModBlocks.JIMSONWEED_BLOCK.get(), "曼陀罗合金块");
        add(ModBlocks.FORGING_TABLE.get(), "锻打台");
        add(ModBlocks.MODULAR_DISPLAY_FRAME.get(), "组合展示框");
        add(ModItems.JIMSONWEED.get(), "曼陀罗合金");
        add("material.tinkersmastermind.jimsonweed","曼陀罗");

        add(ModItems.CORAL.get(), "珊瑚");
        add("material.tinkersmastermind.coral","珊瑚");

        add(ModItems.VOMIT.get(), "呕吐物");
        add(ModItems.INSOLE.get(), "鞋垫");
        add(ModItems.NETHER_FORTRESS_COMPASS.get(), "下界堡垒指南针");
        add(ModEffects.POISON_RESIST.get(),"猛毒耐性");
        add(ModEffects.FOOT_CLEAN.get(),"干净的脚");
        add(ModEffects.FOOT_ODOR.get(),"脚臭");
        add(ModEffects.STAGGER.get(),"踉跄");
        add("effect.tinkersmastermind.stagger.description","不能用物品（举盾、拉弓、吃喝、匠魂的右键技能等），也不能用武器的特殊技（蓄力攻击、连段分支）。普通攻击和移动不受影响。");

        add("modifier.tinkersmastermind.insole.description","记得洗脚.");
        add("itemGroup.tinkersmastermind.tab","匠魂长阶");

        add("item.tinkersmastermind.molten_zombie_iron_bucket", "熔融僵尸铁桶");
        add("fluid_type.tinkersmastermind.molten_zombie_iron", "熔融僵尸铁");
        add("block.tinkersmastermind.molten_zombie_iron_fluid", "熔融僵尸铁");

        add("fluid_type.tinkersmastermind.molten_jimsonweed", "熔融曼陀罗合金");
        add("block.tinkersmastermind.molten_jimsonweed_fluid", "熔融曼陀罗合金");
        add("item.tinkersmastermind.molten_jimsonweed_bucket", "熔融曼陀罗合金桶");

        add("fluid_type.tinkersmastermind.molten_coral", "熔融珊瑚");
        add("item.tinkersmastermind.molten_coral_bucket", "熔融珊瑚桶");
        add("block.tinkersmastermind.molten_coral_fluid", "熔融珊瑚");

        add("modifier.tinkersmastermind.rotten","霉味");
        add("modifier.tinkersmastermind.hungry","我饿了");
        add("modifier.tinkersmastermind.bluster","爆裂");
        add("modifier.tinkersmastermind.feeding","投喂");
        add("modifier.tinkersmastermind.foot_odor","脚臭");
        add("modifier.tinkersmastermind.dumb", "愚钝");
        add("modifier.tinkersmastermind.dumb.flavor", "毫无意义。");
        add("modifier.tinkersmastermind.dumb.description", "没有任何效果，只会占用一个升级槽。");
        add("modifier.tinkersmastermind.shield_breaking","碎盾者");
        add("modifier.tinkersmastermind.smash","锤击");
        add("modifier.tinkersmastermind.big_smashing","巨型粉碎");
        add("modifier.tinkersmastermind.big_smashing.flavor","更大的粉碎.");
        add("modifier.tinkersmastermind.big_smashing.description","箭矢命中时破碎，在更大的范围内释放所装载流体的效果.");
        add("modifier.tinkersmastermind.big_smashing.format","%s (%s)");
        add("modifier.tinkersmastermind.big_smashing.empty_to_swap","除非清空巨型粉碎的容量，否则无法提升容量");
        add("modifier.tinkersmastermind.stickin","见缝插针");
        add("modifier.tinkersmastermind.charge","储能");
        add("modifier.tinkersmastermind.poison_sparkle","毒性荆棘");
        add("modifier.tinkersmastermind.poison_erosion","毒性腐蚀");
        add("modifier.tinkersmastermind.heavy_poison","猛毒");
        add("modifier.tinkersmastermind.double_shot","双头锥刺");
        add("modifier.tinkersmastermind.leap_slash","跳斩");
        add("modifier.tinkersmastermind.rotten.flavor","就像在炫腐肉.");
        add("modifier.tinkersmastermind.rotten.description","做出来的工具可以吃.");
        add("modifier.tinkersmastermind.double_shot.flavor","AN94,但是在我的世界");
        add("modifier.tinkersmastermind.double_shot.description","对目标施加一次相同的物理伤害.");
        add("modifier.tinkersmastermind.hungry.flavor","我说饿了吗?如饿.");
        add("modifier.tinkersmastermind.hungry.description","穿上护甲会获得饥饿效果.被攻击有概率回复饱食度.");
        add("modifier.tinkersmastermind.bluster.flavor","苦力怕发射器.");
        add("modifier.tinkersmastermind.bluster.description","在箭矢落点产生一次爆炸.");
        add("modifier.tinkersmastermind.feeding.flavor","有一种饿是我觉得你饿.");
        add("modifier.tinkersmastermind.feeding.description","给命中的实体回复饱食度,当然会喂撑着.");
        add("modifier.tinkersmastermind.foot_odor.flavor","方块世界偶遇玉足,脱下鞋子强如怪物,拼劲全力无法战胜.");
        add("modifier.tinkersmastermind.foot_odor.description","并非饭盒.");
        add("modifier.tinkersmastermind.shield_breaking.flavor","把你的脸从那个破木板后伸出来!");
        add("modifier.tinkersmastermind.shield_breaking.description","你的劈刀可以破盾，根据伤害额外损耗目标盾牌耐久并增加破盾时间");
        add("modifier.tinkersmastermind.smash.flavor","送你的敌人去见解压软件去吧");
        add("modifier.tinkersmastermind.smash.description","右键可以蓄力攻击，最高造成2倍的伤害。");
        add("modifier.tinkersmastermind.leap_slash.flavor","我在等CD，你在等什么？");
        add("modifier.tinkersmastermind.leap_slash.description","位于空中时额外造成1.5点伤害，右键使使用者腾空。");
        // 蓄力攻击 (武器自带的词条)
        add("modifier.tinkersmastermind.cleaver_charge", "蓄力重劈");
        add("modifier.tinkersmastermind.cleaver_charge.flavor", "攒足了劲，一刀两断。");
        add("modifier.tinkersmastermind.cleaver_charge.description", "潜行按住左键蓄力，松开劈出。蓄得越久伤害越高，从 1 倍涨到最高 1.5 倍，蓄满要一次半攻击的时间（跟攻速挂钩），按一下就松开和普通攻击一样。蓄满的一瞬间松开算暴击，之后会慢慢回落，要掐准时机。");
        add("modifier.tinkersmastermind.cleaver_guard", "横刀格挡");
        add("modifier.tinkersmastermind.cleaver_guard.flavor", "刀身够宽，就是一面盾。");
        add("modifier.tinkersmastermind.cleaver_guard.description", "潜行按住右键，横过刀身当盾，挡下正面的攻击（举起来后可以松开潜行，松开右键放下）。每下最多挡劈刀的格挡量（基础 10 点），挡下的伤害扣盾值；劈刀的盾值上限 40，比普通盾高。盾值扣光就破防，劈刀冷却 5 秒。副手拿着盾时右键照常举盾。");
        add("modifier.tinkersmastermind.axe_charge", "盾后蓄劈");
        add("modifier.tinkersmastermind.axe_charge.flavor", "盾后藏斧。");
        add("modifier.tinkersmastermind.axe_charge.description", "副手持盾时潜行按住左键蓄力，松开劈出，伤害从 1 倍涨到最高 1.75 倍，蓄满后会慢慢回落。打中举盾的玩家会让盾冷却，蓄得越满越久（最多 10 秒）。");
        add("modifier.tinkersmastermind.sledge_whirl", "回旋重锤");
        add("modifier.tinkersmastermind.sledge_whirl.flavor", "转起来就停不下来。");
        add("modifier.tinkersmastermind.sledge_whirl.description", "潜行按住左键蓄力，松开抡锤转一圈，打中周围 3 格内的所有敌人并向外击退。蓄满要一次半攻击的时间（跟攻速挂钩），早松开像没等攻击冷却一样伤害打折，蓄满伤害 1.5 倍，之后会慢慢回落。转完之前（0.6 秒）不能再蓄力。");
        add("modifier.tinkersmastermind.broad_axe_whirl", "旋风霹雳斩");
        add("modifier.tinkersmastermind.broad_axe_whirl.flavor", "旋风霹雳斩！");
        add("modifier.tinkersmastermind.broad_axe_whirl.description", "长按右键蓄力（蓄力时减速），松开转一圈，打中周围 3 格内的所有敌人并向外击退，蓄满要一次攻击的时间（跟攻速挂钩），早松开像没等攻击冷却一样伤害打折，蓄满伤害 1.5 倍，之后会慢慢回落。转完之前（0.6 秒）不能再蓄力。板斧是双手武器，副手不能用，所以不能举盾，副手拿着盾也照样蓄力。");
        add("modifier.tinkersmastermind.katana_iai", "居合");
        add("modifier.tinkersmastermind.katana_iai.flavor", "刀未出鞘，胜负已分。");
        add("modifier.tinkersmastermind.katana_iai.description", "长按右键蓄力（蓄力时减速），蓄满后松开拔刀横扫，打中身前 5 格、左右各 2 格内的所有敌人，造成 2 倍伤害，打中举盾的玩家会让盾冷却 10 秒。松开那一刻按着潜行（Shift）则改为突进斩：先向前冲 3 格（前面有敌人时冲到它跟前就停），再在落点横扫身前 240° 的范围（同样向前 5 格、左右各 2 格），伤害和让盾冷却都一样。没蓄满就松开则收刀，不出手。副手拿着盾时右键举盾。居合（两种都算）打中敌人时给这把武士刀攒 2 格气，见纵剑气。");
        add("modifier.tinkersmastermind.katana_qi", "纵剑气");
        add("modifier.tinkersmastermind.katana_qi.flavor", "刀未至，气先到。");
        add("modifier.tinkersmastermind.katana_qi.description", "潜行按住左键举刀蓄力，蓄满（要一次半攻击的时间，跟攻速挂钩）后松开，竖劈出一道剑气，水平向前飞 16 格，碰到敌人才造成伤害（1.5 倍，算暴击）；剑气穿过敌人继续飞，每个敌人只打一次，撞到方块就散。蓄满以后不会回落，什么时候松开都一样。没蓄满就松开不放剑气，改为往前砍一下，和劈刀没蓄满时一样：蓄得越久伤害越高，早松开吃攻击冷却惩罚，点一下就松开只有约 2 成伤害；这一下算普通攻击，不扣气。剑气飞出去后换掉武器就会消散。每道剑气要消耗 3 格气：这把武士刀普通攻击打中敌人攒 1 格，居合打中攒 2 格，最多存 3 格（物品栏里耐久条下面的一排小格）；不满 3 格时潜行左键就是普通攻击，放出剑气时扣掉 3 格，打没打中都扣，剑气打中不攒气。副手空着时双手把刀举过头顶，再双手竖劈。");
        add("tooltip.tinkersmastermind.qi", "剑气：%s / %s");
        add("modifier.tinkersmastermind.sword_flourish", "剑花");
        add("modifier.tinkersmastermind.sword_flourish.flavor", "一劈落地，顺手挽个剑花。");
        add("modifier.tinkersmastermind.sword_flourish.description", "跳劈之后紧接着左键（在连段窗口内），劈下后转一圈剑花：劈按轻击的数值打，剑花转到一半时打中身边 2.5 格内的其他敌人，造成一半伤害。打出剑花后攻击冷却减少 20%。副手拿着盾等东西时也能接。");
        add("modifier.tinkersmastermind.vein_hammer_slam", "敲山震虎");
        add("modifier.tinkersmastermind.vein_hammer_slam.flavor", "先敲一下打个招呼，再来一下送你上路。");
        add("modifier.tinkersmastermind.vein_hammer_slam.description", "左键之后紧接着跳劈（在连段窗口内），先敲头，再举锤大力砸下：敲头造成跳劈 0.67 倍的伤害，打中的目标缓慢 V（减速 75%）0.75 秒，打在盾上直接破盾（同原版斧头，破盾时也给缓慢）；砸下时对同一个目标再打一下，造成 1 倍伤害。副手拿着盾等东西时也能接。");
        add("modifier.tinkersmastermind.halberd_thrust", "顺势突刺");
        add("modifier.tinkersmastermind.halberd_thrust.flavor", "一挥未尽，顺势一刺。");
        add("modifier.tinkersmastermind.halberd_thrust.description", "左键之后紧接着疾跑攻击（在连段窗口内），改成向前刺，按轻击的数值打。打在盾上时低破盾：按伤害的 0.75 倍扣盾值。");
        add("modifier.tinkersmastermind.halberd_whirl", "蓄力回旋斩");
        add("modifier.tinkersmastermind.halberd_whirl.flavor", "长柄一转，四面皆空。");
        add("modifier.tinkersmastermind.halberd_whirl.description", "长按右键蓄力（蓄力时减速），松开转一圈，打中周围 4 格内（和戟的攻击距离一样）的所有敌人并向外击退，蓄满要一次攻击的时间（跟攻速挂钩），早松开像没等攻击冷却一样伤害打折，蓄满伤害 1.5 倍，之后会慢慢回落。转完之前（0.6 秒）不能再蓄力。戟是双手武器，副手不能用，副手拿着盾也照样蓄力。");
        add("modifier.tinkersmastermind.kama_pull", "钩镰");
        add("modifier.tinkersmastermind.kama_pull.flavor", "过来吧你。");
        add("modifier.tinkersmastermind.kama_pull.description", "长按右键举起短刃镰，蓄满（0.6 秒）后松开，把镰刀往前甩出再拉回，把身前 6 格、左右各 2 格内的敌人拉到身边，不造成伤害，也不会进入攻击冷却，拉过来可以马上打。没蓄满就松开则作废。副手拿着盾或匠魂武器时，右键是举盾或副手攻击，要潜行长按右键才举刀。");
        add("modifier.tinkersmastermind.scythe_pull", "死神之钩");
        add("modifier.tinkersmastermind.scythe_pull.flavor", "镰刀所及，无处可逃。");
        add("modifier.tinkersmastermind.scythe_pull.description", "副手没拿盾时长按右键举起镰刀，蓄满（0.6 秒）后松开，把镰刀往前甩出再拉回，把身前 7 格、左右各 2.5 格内的敌人拉到身边，不造成伤害，也不会进入攻击冷却，拉过来可以马上打。没蓄满就松开则作废。");
        add("modifier.tinkersmastermind.dagger_backstep", "后撤步");
        add("modifier.tinkersmastermind.dagger_backstep.flavor", "打一下，退一步，再打一下。");
        add("modifier.tinkersmastermind.dagger_backstep.description", "右键往后小跳一格，最多连续 5 次，之后要等 3 秒（停手 3 秒也会重新计数）。副手拿着盾时右键举盾；双手都拿匕首时右键是副手攻击，要潜行右键才后撤。只能在地上用。");
        add("modifier.tinkersmastermind.shortbow_backstep", "后跳步");
        add("modifier.tinkersmastermind.shortbow_backstep.flavor", "拉开距离，才好放箭。");
        add("modifier.tinkersmastermind.shortbow_backstep.description", "潜行时按跳跃，向后跳出约 3 格，冷却 5 秒。");
        add("modifier.tinkersmastermind.sword_pommel", "剑柄敲头");
        add("modifier.tinkersmastermind.sword_pommel.flavor", "剑柄也是剑的一部分。");
        add("modifier.tinkersmastermind.sword_pommel.description", "副手没拿盾时按住右键摆出架势（不减速，蓄力时也不减速）。架势中长按左键蓄力，把剑翻过来握住剑刃、举过头顶；蓄满（0.4 秒）后松开，用剑柄砸向准星对着的敌人，造成普通攻击的伤害，并让目标缓慢 V（减速 75%）0.75 秒；打中举盾的玩家会让盾冷却 5 秒，也给缓慢。没蓄满就松开、或蓄力时松开右键则作废。双手都拿匠魂武器时要潜行右键才摆架势。");
        add("pack.tinkersmastermind.tool_traits", "匠魂长阶：武器自带的动作词条");
        add("modifier.tinkersmastermind.charge.flavor","刑啊，很刑啊");
        add("modifier.tinkersmastermind.charge.description","使你的弓可以蓄力更久，发射的初速度更高");
        add("modifier.tinkersmastermind.stickin.flavor","那可要对准了");
        add("modifier.tinkersmastermind.stickin.description","基于基础伤害额外造成一次穿甲伤害，等级越高比例越高");
        add("modifier.tinkersmastermind.poison_sparkle.flavor","毒雷系.");
        add("modifier.tinkersmastermind.poison_sparkle.description","减免魔法伤害.被攻击时会给来源施加中毒效果.");
        add("modifier.tinkersmastermind.poison_erosion.flavor","毒蚀一体.");
        add("modifier.tinkersmastermind.poison_erosion.description","尽量不要碰这个东西,会中毒.");
        add("modifier.tinkersmastermind.heavy_poison.flavor","不能舔.");
        add("modifier.tinkersmastermind.heavy_poison.description","攻击会施加中毒效果.目标剩余中毒时间越长,伤害越高");
        add("modifier.tinkersmastermind.coral_healing","珊瑚愈合");
        add("modifier.tinkersmastermind.coral_healing.flavor","海洋的祝福.");
        add("modifier.tinkersmastermind.coral_healing.description","攻击或挖掘后有概率产生生命恢复效果.");

        add("modifier.tinkersmastermind.coral_boost","珊瑚动力");
        add("modifier.tinkersmastermind.coral_boost.flavor","更强的生命力.");
        add("modifier.tinkersmastermind.coral_boost.description","提高最大生命值上限.");
        add("modifier.tinkersmastermind.coral_hardening","珊瑚硬化");
        add("modifier.tinkersmastermind.coral_hardening.flavor","海洋的守护.");
        add("modifier.tinkersmastermind.coral_hardening.description","溺水时,减少受到的窒息伤害,回复氧气值与速度提升效果.");
        add("jei.tinkersmastermind.forging", "锻打");
        add("jei.tinkersmastermind.forging.temperature", "锻打温度：%s-%s C");
        add("jei.tinkersmastermind.forging.byproduct", "失败产物");

    }
}
