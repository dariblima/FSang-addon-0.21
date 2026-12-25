package net.fsangdoomsday;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

/** Estado salvo no mundo: sobrevive a reinicios. */
public class State extends SavedData {
    enum Phase { IDLE, INCURSION, ENDED, REBORN }

    Phase phase = Phase.IDLE;
    UUID incursor;
    BlockPos core;
    int ticks, offlineTicks;
    boolean graceUsed, built;

    static State get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(State::load, State::new, Doomsday.ID);
    }

    static State load(CompoundTag t) {
        State s = new State();
        s.phase = Phase.values()[t.getInt("phase")];
        if (t.hasUUID("incursor")) s.incursor = t.getUUID("incursor");
        if (t.contains("core")) s.core = BlockPos.of(t.getLong("core"));
        s.ticks = t.getInt("ticks");
        s.offlineTicks = t.getInt("offline");
        s.graceUsed = t.getBoolean("graceUsed");
        s.built = t.getBoolean("built");
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putInt("phase", phase.ordinal());
        if (incursor != null) t.putUUID("incursor", incursor);
        if (core != null) t.putLong("core", core.asLong());
        t.putInt("ticks", ticks);
        t.putInt("offline", offlineTicks);
        t.putBoolean("graceUsed", graceUsed);
        t.putBoolean("built", built);
        return t;
    }
}
