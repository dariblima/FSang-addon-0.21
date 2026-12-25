package net.fsangdoomsday;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

@Mod(Doomsday.ID)
public class Doomsday {
    public static final String ID = "fsangdoomsday";

    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);

    static final RegistryObject<Block> HEART_BLOCK = BLOCKS.register("bloco_coracao", () -> new Block(
            BlockBehaviour.Properties.of().strength(5.0F, 3600000.0F).lightLevel(s -> 15)
                    .pushReaction(PushReaction.BLOCK).noLootTable()));
    static final RegistryObject<Item> HEART = ITEMS.register("coracao",
            () -> new HeartItem(new Item.Properties().stacksTo(1).fireResistant()));

    static final RegistryObject<Block> LOG = block("tronco_da_vida", 3.0F);
    static final RegistryObject<Block> COSMIC_ORE = block("minerio_cosmico", 4.0F);
    static final RegistryObject<Block> DEAD_CORE = block("nucleo_morto", 3.0F);
    static final RegistryObject<Block> PEDESTAL = BLOCKS.register("pedestal", () -> new Block(
            BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).lightLevel(s -> 12).noLootTable()));

    static final RegistryObject<Item> LOG_ITEM = ITEMS.register("tronco_da_vida",
            () -> new BlockItem(LOG.get(), new Item.Properties()));
    static final RegistryObject<Item> SCROLL = ITEMS.register("pergaminho_valhalla",
            () -> new Item(new Item.Properties().stacksTo(1)));
    static final RegistryObject<Item> BOOK = ITEMS.register("livro_criador",
            () -> new Item(new Item.Properties().stacksTo(1).fireResistant()));

    private static RegistryObject<Block> block(String name, float strength) {
        return BLOCKS.register(name, () -> new Block(BlockBehaviour.Properties.of().strength(strength)));
    }

    static final ForgeConfigSpec.IntValue CAST_SECONDS, COOLDOWN_SECONDS;
    static final ForgeConfigSpec.BooleanValue NO_KILL;
    static final ForgeConfigSpec CONFIG;
    static final ForgeConfigSpec.ConfigValue<List<? extends String>> ORDER;
    static final ForgeConfigSpec.IntValue SEAL_SECONDS, GRACE_SECONDS;
    static final ForgeConfigSpec.BooleanValue TRAP;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        ORDER = b.comment("Dimensoes seladas, em ordem").defineList("ordem",
                List.of("minecraft:the_end", "minecraft:the_nether", "minecraft:overworld"),
                o -> o instanceof String);
        SEAL_SECONDS = b.comment("Segundos entre selamentos e duracao da janela final")
                .defineInRange("intervalo", 300, 5, 3600);
        GRACE_SECONDS = b.comment("Tolerancia (uma unica vez) para reconectar")
                .defineInRange("reconexao", 30, 0, 600);
        TRAP = b.comment("Prender o incursor em Valhalla desde que pega o coracao")
                .define("prenderIncursor", false);
        NO_KILL = b.comment("Criador imune ao /kill").define("criadorImuneKill", true);
        CAST_SECONDS = b.comment("Segundos parado para o pergaminho funcionar (0 = imediato)")
                .defineInRange("conjuracaoPergaminho", 5, 0, 60);
        COOLDOWN_SECONDS = b.comment("Recarga do pergaminho")
                .defineInRange("recargaPergaminho", 30, 0, 3600);
        CONFIG = b.build();
    }

    public Doomsday() {
        BLOCKS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, CONFIG);
        MinecraftForge.EVENT_BUS.register(Incursion.class);
        MinecraftForge.EVENT_BUS.register(Extras.class);
    }
}
