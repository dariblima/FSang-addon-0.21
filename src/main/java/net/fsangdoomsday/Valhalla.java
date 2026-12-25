package net.fsangdoomsday;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.registries.ForgeRegistries;

/** Constroi Valhalla: ilha-nuvem 100x100, ponte e a Arvore da Vida. */
public class Valhalla {
    static final ResourceKey<Level> BELICO = ResourceKey.create(Registries.DIMENSION,
            new ResourceLocation(Doomsday.ID, "mundo_belico"));
    static final BlockPos PEDESTAL_POS = new BlockPos(0, 65, 40);

    static void send(ServerPlayer p) {
        if (!State.get(p.server).built) build(p.server);
        p.stopRiding();
        p.teleportTo(p.server.getLevel(Incursion.VALHALLA), 0.5, 66, 20.5, 180, 0);
    }

    static void toBelico(ServerPlayer p) {
        ServerLevel w = p.server.getLevel(BELICO);
        w.getChunk(0, 0);
        int y = w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, 0);
        p.stopRiding();
        p.teleportTo(w, 0.5, y + 1, 0.5, 0, 0);
    }

    static void pedestal(MinecraftServer server, boolean on) {
        server.getLevel(Incursion.VALHALLA).setBlockAndUpdate(PEDESTAL_POS,
                (on ? Doomsday.PEDESTAL.get() : Blocks.AIR).defaultBlockState());
    }

    private static void set(ServerLevel v, int x, int y, int z, Block b) {
        v.setBlock(new BlockPos(x, y, z), b.defaultBlockState(), 2);
    }

    /** Nuvem arredondada: um circulo central e doze "gomos" na borda. */
    private static boolean cloud(int x, int z) {
        if (x * x + z * z <= 38 * 38) return true;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            double dx = x - 37 * Math.cos(a), dz = z - 37 * Math.sin(a);
            if (dx * dx + dz * dz <= 13 * 13) return true;
        }
        return false;
    }

    private static void cluster(ServerLevel v, int x, int z, Block b) {
        for (int i = 0; i < 4; i++) set(v, x + i % 2, 65, z + i / 2, b);
    }

    static void build(MinecraftServer server) {
        ServerLevel v = server.getLevel(Incursion.VALHALLA);
        for (int x = -50; x <= 50; x++) for (int z = -50; z <= 50; z++) {
            if (!cloud(x, z)) continue;
            for (int y = 62; y <= 64; y++) set(v, x, y, z, y == 64 ? Blocks.YELLOW_CONCRETE : Blocks.YELLOW_TERRACOTTA);
        }
        for (int z = -140; z <= -46; z++) for (int x = -1; x <= 1; x++) set(v, x, 64, z, Blocks.YELLOW_CONCRETE);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) {
            if (x * x + z * z <= 144) set(v, x, 64, z - 150, Blocks.YELLOW_CONCRETE);
        }

        Block uru = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("fsang", "uru_ore"));
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI / 5;
            if (uru != null && uru != Blocks.AIR) cluster(v, (int) (30 * Math.cos(a)), (int) (30 * Math.sin(a)), uru);
            cluster(v, (int) (18 * Math.cos(a + 0.3)), (int) (18 * Math.sin(a + 0.3)) - 6, Doomsday.COSMIC_ORE.get());
            // Pinheiros, para a madeira das receitas
            int tx = (int) (40 * Math.cos(a + 0.15)), tz = (int) (40 * Math.sin(a + 0.15));
            for (int y = 65; y < 70; y++) set(v, tx, y, tz, Blocks.SPRUCE_LOG);
        }
        tree(v, new BlockPos(0, 65, -150));
    }

    private static void tree(ServerLevel v, BlockPos base) {
        Block log = Doomsday.LOG.get();
        for (int y = 7; y <= 15; y++) {
            int r = y < 9 ? 5 : y < 13 ? 7 : y < 15 ? 5 : 3;
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                if (x * x + z * z > r * r + 1) continue;
                boolean glow = Math.floorMod(x * 7 + y * 3 + z * 5, 11) == 0;
                set(v, x, base.getY() + y, base.getZ() + z, glow ? Blocks.OCHRE_FROGLIGHT : Blocks.YELLOW_STAINED_GLASS);
            }
        }
        for (int y = 0; y < 10; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            set(v, x, base.getY() + y, base.getZ() + z, log);
        }
        for (int i = 2; i <= 5; i++) {
            set(v, i, base.getY(), base.getZ(), log);
            set(v, -i, base.getY(), base.getZ(), log);
            set(v, 0, base.getY(), base.getZ() - i, log);
        }
        State s = State.get(v.getServer());
        s.core = base.above(2);
        s.built = true;
        s.setDirty();
        if (s.phase == State.Phase.IDLE) v.setBlockAndUpdate(s.core, Doomsday.HEART_BLOCK.get().defaultBlockState());
    }
}
