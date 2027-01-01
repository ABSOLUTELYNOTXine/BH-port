package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.absolutelynotxine.boh.entity.AquaticCreatureEntity;
import com.absolutelynotxine.boh.entity.GroundCreatureEntity;
import net.minecraft.world.level.block.Block;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import com.absolutelynotxine.boh.registry.GiantPuyaBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, BeastsOfTheHorizon.MOD_ID);

    public static final Map<String, RegistryObject<Block>> BLOCKS_BY_ID = registerBlocks();

    private ModBlocks() {
    }

    private static Map<String, RegistryObject<Block>> registerBlocks() {
        Map<String, RegistryObject<Block>> blocks = new LinkedHashMap<>();
        blocks.put("archelon_egg", BLOCKS.register("archelon_egg", () -> createBlock("archelon_egg")));
        blocks.put("baluar_egg", BLOCKS.register("baluar_egg", () -> createBlock("baluar_egg")));
        blocks.put("cattail_bottom", BLOCKS.register("cattail_bottom", () -> createBlock("cattail_bottom")));
        blocks.put("cattail_top", BLOCKS.register("cattail_top", () -> createBlock("cattail_top")));
        blocks.put("golden_puya_alpestris", BLOCKS.register("golden_puya_alpestris", () -> createBlock("golden_puya_alpestris")));
        blocks.put("golden_puya_base", BLOCKS.register("golden_puya_base", () -> createBlock("golden_puya_base")));
        blocks.put("golden_puya_trunk", BLOCKS.register("golden_puya_trunk", () -> createBlock("golden_puya_trunk")));
        blocks.put("leefructus_amber", BLOCKS.register("leefructus_amber", () -> createBlock("leefructus_amber")));
        blocks.put("leefructus_amethyst", BLOCKS.register("leefructus_amethyst", () -> createBlock("leefructus_amethyst")));
        blocks.put("leefructus_lapis", BLOCKS.register("leefructus_lapis", () -> createBlock("leefructus_lapis")));
        blocks.put("leefructus_opal", BLOCKS.register("leefructus_opal", () -> createBlock("leefructus_opal")));
        blocks.put("leefructus_ruby", BLOCKS.register("leefructus_ruby", () -> createBlock("leefructus_ruby")));
        blocks.put("pebasiconcha_eggs", BLOCKS.register("pebasiconcha_eggs", () -> createBlock("pebasiconcha_eggs")));
        blocks.put("puya_alpestris", BLOCKS.register("puya_alpestris", () -> createBlock("puya_alpestris")));
        blocks.put("puya_alpestris_giant", BLOCKS.register("puya_alpestris_giant", () -> createBlock("puya_alpestris_giant")));
        blocks.put("puya_base", BLOCKS.register("puya_base", () -> createBlock("puya_base")));
        blocks.put("puya_trunk", BLOCKS.register("puya_trunk", () -> createBlock("puya_trunk")));
        blocks.put("slime_trail", BLOCKS.register("slime_trail", () -> createBlock("slime_trail")));
        return Map.copyOf(blocks);
    }

    private static Block createBlock(String id) {
        BlockBehaviour.Properties plant = BlockBehaviour.Properties.copy(Blocks.FERN).instabreak().noCollission();

        if (id.equals("archelon_egg")) {
            return new HatchableEggBlock(
                    () -> ModEntityTypes.ARCHELON.get(),
                    BlockBehaviour.Properties.copy(Blocks.TURTLE_EGG).strength(0.5F),
                    1000,
                    16,
                    0.0F,
                    1.0F,
                    0.2F
            );
        }

        if (id.equals("baluar_egg")) {
            return new HatchableEggBlock(
                    () -> ModEntityTypes.BALUAR.get(),
                    BlockBehaviour.Properties.copy(Blocks.TURTLE_EGG).strength(0.5F),
                    20,
                    1,
                    0.1F,
                    4.0F,
                    0.0F
            );
        }

        if (id.equals("pebasiconcha_eggs")) {
            return new PebasiconchaEggBlock(
                    BlockBehaviour.Properties.copy(Blocks.TURTLE_EGG).strength(0.2F).randomTicks()
            );
        }

        if (id.equals("slime_trail")) {
            return new TemporaryTrailBlock(
                    BlockBehaviour.Properties.copy(Blocks.SLIME_BLOCK)
                            .noCollission()
                            .noOcclusion()
                            .strength(0.0F)
                            .friction(0.03F)
            );
        }

        if (id.equals("cattail_bottom")) {
            return new CattailBottomBlock(BLOCKS_BY_ID.get("cattail_top"), plant);
        }

        if (id.equals("cattail_top")) {
            return new CattailTopBlock(BLOCKS_BY_ID.get("cattail_bottom"), plant);
        }

        if (id.equals("puya_alpestris_giant")) {
            return new GiantPuyaBlock(BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.PLANT)
                    .strength(0.4F)
                    .sound(net.minecraft.world.level.block.SoundType.GRASS)
                    .noOcclusion());
        }

        if (id.equals("puya_base")) {
            return new PuyaBaseBlock(BLOCKS_BY_ID.get("puya_trunk"), BLOCKS_BY_ID.get("puya_alpestris"), plant);
        }

        if (id.equals("golden_puya_base")) {
            return new PuyaBaseBlock(BLOCKS_BY_ID.get("golden_puya_trunk"), BLOCKS_BY_ID.get("golden_puya_alpestris"), plant);
        }

        if (id.equals("puya_trunk")) {
            return new PuyaPartBlock(BLOCKS_BY_ID.get("puya_base"), plant);
        }

        if (id.equals("puya_alpestris")) {
            return new PuyaPartBlock(BLOCKS_BY_ID.get("puya_trunk"), plant);
        }

        if (id.equals("golden_puya_trunk")) {
            return new PuyaPartBlock(BLOCKS_BY_ID.get("golden_puya_base"), plant);
        }

        if (id.equals("golden_puya_alpestris")) {
            return new PuyaPartBlock(BLOCKS_BY_ID.get("golden_puya_trunk"), plant);
        }

        if (id.startsWith("leefructus_")) {
            return new LeefructusBlock(
                    BlockBehaviour.Properties.copy(Blocks.FERN)
                            .strength(0.0F)
                            .noCollission()
                            .lightLevel(state -> 4)
                            .offsetType(BlockBehaviour.OffsetType.XZ)
            );
        }

        if (id.startsWith("puya_") || id.startsWith("golden_puya_")) {
            return new BushBlock(plant);
        }

        if (id.equals("slime_trail")) {
            return new Block(BlockBehaviour.Properties.copy(Blocks.SLIME_BLOCK).strength(0.2F));
        }

        return new Block(BlockBehaviour.Properties.copy(Blocks.MOSS_BLOCK).strength(0.5F));
    }
}
