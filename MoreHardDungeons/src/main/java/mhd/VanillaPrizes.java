package mhd;

import net.minecraft.world.item.*;

final class VanillaPrizes {
  interface Register {
    void add(String name, Item item, String snbt);
  }

  static void register(Register r) {
    r.add(
        "resistance_4_10m",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.resistance_4_10m\",\"italic\":false}'},MHDReward:\"resistance_4_10m\",CustomPotionColor:5402091,CustomPotionEffects:[{Id:11b,Amplifier:3b,Duration:12000,\"forge:id\":\"minecraft:resistance\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "regeneration_5_10m",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.regeneration_5_10m\",\"italic\":false}'},MHDReward:\"regeneration_5_10m\",CustomPotionColor:16533655,CustomPotionEffects:[{Id:10b,Amplifier:4b,Duration:12000,\"forge:id\":\"minecraft:regeneration\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "regeneration",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.regeneration\",\"italic\":false}'},MHDReward:\"regeneration\",CustomPotionColor:15690145,CustomPotionEffects:[{Id:10b,Amplifier:0b,Duration:12000,\"forge:id\":\"minecraft:regeneration\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "instant_health",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.instant_health\",\"italic\":false}'},MHDReward:\"instant_health\",CustomPotionColor:15468836,CustomPotionEffects:[{Id:6b,Amplifier:4b,Duration:1,\"forge:id\":\"minecraft:instant_health\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "endless_stew",
        Items.SUSPICIOUS_STEW,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.endless_stew\",\"italic\":false}'},MHDReward:\"endless_stew\",Effects:[{EffectId:23,EffectDuration:12000,\"forge:effect_id\":\"minecraft:saturation\"}]}");
    r.add(
        "magma_broth",
        Items.SUSPICIOUS_STEW,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.magma_broth\",\"italic\":false}'},MHDReward:\"magma_broth\",Effects:[{EffectId:12,EffectDuration:18000,\"forge:effect_id\":\"minecraft:fire_resistance\"}]}");
    r.add(
        "iron_skin",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.iron_skin\",\"italic\":false}'},MHDReward:\"iron_skin\",CustomPotionColor:10271449,CustomPotionEffects:[{Id:11b,Amplifier:2b,Duration:3600,\"forge:id\":\"minecraft:resistance\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "night_elixir",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.night_elixir\",\"italic\":false}'},MHDReward:\"night_elixir\",CustomPotionColor:8409321,CustomPotionEffects:[{Id:16b,Amplifier:0b,Duration:18000,\"forge:id\":\"minecraft:night_vision\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "swift_soup",
        Items.SUSPICIOUS_STEW,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.swift_soup\",\"italic\":false}'},MHDReward:\"swift_soup\",Effects:[{EffectId:1,EffectDuration:6000,\"forge:effect_id\":\"minecraft:speed\"}]}");
    r.add(
        "siege_tonic",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.siege_tonic\",\"italic\":false}'},MHDReward:\"siege_tonic\",CustomPotionColor:11935555,CustomPotionEffects:[{Id:5b,Amplifier:3b,Duration:6000,\"forge:id\":\"minecraft:strength\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "resistance_4",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.resistance_4\",\"italic\":false}'},MHDReward:\"resistance_4\",CustomPotionColor:8343767,CustomPotionEffects:[{Id:11b,Amplifier:3b,Duration:3600,\"forge:id\":\"minecraft:resistance\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "healing_boost",
        Items.POTION,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.healing_boost\",\"italic\":false}'},MHDReward:\"healing_boost\",CustomPotionColor:3469228,CustomPotionEffects:[{Id:0b,Amplifier:0b,Duration:3600,\"forge:id\":\"more_hard_dungeons:healing_boost\",ShowParticles:1b,ShowIcon:1b}]}");
    r.add(
        "regen_stew",
        Items.SUSPICIOUS_STEW,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.regen_stew\",\"italic\":false}'},MHDReward:\"regen_stew\",Effects:[{EffectId:10,EffectDuration:12000,\"forge:effect_id\":\"minecraft:regeneration\"}]}");
    r.add(
        "resistance_stew",
        Items.SUSPICIOUS_STEW,
        "{display:{Name:'{\"translate\":\"item.more_hard_dungeons.resistance_stew\",\"italic\":false}'},MHDReward:\"resistance_stew\",Effects:[{EffectId:11,EffectDuration:12000,\"forge:effect_id\":\"minecraft:resistance\"}]}");
  }
}
