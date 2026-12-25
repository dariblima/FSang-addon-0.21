package net.fsangdoomsday;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

import java.util.List;

public class Incursion {
    static final ResourceKey<Level> VALHALLA = ResourceKey.create(Registries.DIMENSION,
            new ResourceLocation(Doomsday.ID, "valhalla"));

    static boolean sealed(State s, ResourceKey<Level> dim) {
        if (dim == VALHALLA) return false;
        if (dim == Valhalla.BELICO) return s.phase != State.Phase.REBORN;
        if (s.phase == State.Phase.IDLE) return false;
        List<? extends String> order = Doomsday.ORDER.get();
        int i = order.indexOf(dim.location().toString());
        if (i < 0) return false;
        return s.phase != State.Phase.INCURSION || s.ticks >= (i + 1) * Doomsday.SEAL_SECONDS.get() * 20;
    }

    static void say(MinecraftServer server, String text) {
        server.getPlayerList().broadcastSystemMessage(Component.literal(text), false);
    }

    /** Leva ao refugio atual: Valhalla, ou o Mundo Belico depois de criado. */
    static void toRefuge(ServerPlayer p) {
        if (State.get(p.server).phase == State.Phase.REBORN) Valhalla.toBelico(p);
        else Valhalla.send(p);
    }

    static void revert(MinecraftServer server, String reason) {
        State s = State.get(server);
        ServerPlayer p = s.incursor == null ? null : server.getPlayerList().getPlayer(s.incursor);
        if (p != null) p.setGlowingTag(false);
        s.phase = State.Phase.IDLE;
        s.incursor = null;
        s.ticks = s.offlineTicks = 0;
        s.graceUsed = false;
        if (s.core != null) server.getLevel(VALHALLA).setBlockAndUpdate(s.core, Doomsday.HEART_BLOCK.get().defaultBlockState());
        Valhalla.pedestal(server, false);
        s.setDirty();
        say(server, reason);
    }

    private static void beam(ServerPlayer p) {
        DustParticleOptions gold = new DustParticleOptions(new Vector3f(1.0F, 0.8F, 0.1F), 3.0F);
        for (int y = 0; y < 80; y++) {
            for (ServerPlayer viewer : p.serverLevel().players()) {
                p.serverLevel().sendParticles(viewer, gold, true, p.getX(), p.getY() + y, p.getZ(), 4, 0.2, 0.4, 0.2, 0);
            }
        }
    }

    private static void dropHeart(ServerPlayer p) {
        ItemEntity e = new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(),
                new ItemStack(Doomsday.HEART.get()));
        e.setUnlimitedLifetime();
        e.setInvulnerable(true);
        p.level().addFreshEntity(e);
        State s = State.get(p.server);
        s.incursor = null;
        p.setGlowingTag(false);
        s.setDirty();
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !e.getState().is(Doomsday.HEART_BLOCK.get())) return;
        State s = State.get(p.server);
        if (s.phase != State.Phase.IDLE || p.level().dimension() != VALHALLA || !e.getPos().equals(s.core)) return;
        s.phase = State.Phase.INCURSION;
        s.incursor = p.getUUID();
        s.ticks = s.offlineTicks = 0;
        s.graceUsed = false;
        s.setDirty();
        p.setGlowingTag(true);
        say(p.server, "INCURSÃO! " + p.getGameProfile().getName() + " arrancou o coração da Árvore da Vida.");
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        MinecraftServer server = e.getServer();
        State s = State.get(server);
        

        // Rede de seguranca: nada de jogador em dimensao selada, seja qual for o meio usado.
        ServerPlayer inc = s.incursor == null ? null : server.getPlayerList().getPlayer(s.incursor);
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            boolean trapped = p == inc && Doomsday.TRAP.get() && p.level().dimension() != VALHALLA;
            if (p.isAlive() && (trapped || sealed(s, p.level().dimension()))) toRefuge(p);
        }
        if (s.phase != State.Phase.INCURSION) return;

        if (inc == null) {
            if (++s.offlineTicks > Doomsday.GRACE_SECONDS.get() * 20) {
                revert(server, "O incursor não voltou. O coração retornou à árvore.");
            }
            s.setDirty();
            return;
        }

        s.ticks++;
        s.setDirty();
        int step = Doomsday.SEAL_SECONDS.get() * 20;
        int count = Doomsday.ORDER.get().size();
        if (s.ticks % step == 0) {
            int n = s.ticks / step;
            if (n <= count) say(server, "Dimensão selada: " + Doomsday.ORDER.get().get(n - 1));
            if (n == count) {
                Valhalla.pedestal(server, true);
                say(server, "O pedestal surgiu em Valhalla. O incursor tem uma chance.");
            }
            if (n == count + 1) {
                s.phase = State.Phase.ENDED;
                Valhalla.pedestal(server, false);
                s.setDirty();
                say(server, "A janela se fechou. Todos estão presos em Valhalla.");
                return;
            }
        }
        if (s.ticks % 20 == 0) {
            String key = inc.level().dimension().location().toString();
            String number = switch (key) {
                case "minecraft:the_nether" -> "-1";
                case "minecraft:overworld" -> "0";
                case "minecraft:the_end" -> "1";
                case "fsangdoomsday:valhalla" -> "2";
                default -> key;
            };
            int left = (step - s.ticks % step) / 20;
            BlockPos at = inc.blockPosition();
            Component bar = Component.literal(String.format("[%s]  X %d  Y %d  Z %d  |  %d:%02d",
                    number, at.getX(), at.getY(), at.getZ(), left / 60, left % 60));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) p.displayClientMessage(bar, true);
        }
    }

    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent e) {
        MinecraftServer server = e.getEntity().getServer();
        if (server == null) return;
        State s = State.get(server);
        boolean trapped = Doomsday.TRAP.get() && e.getEntity().getUUID().equals(s.incursor)
                && e.getDimension() != VALHALLA;
        if (trapped || sealed(s, e.getDimension())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = State.get(p.server);
        if (!p.getUUID().equals(s.incursor)) return;
        if (s.phase == State.Phase.INCURSION) {
            beam(p);
            revert(p.server, "O incursor morreu. Tudo voltou ao normal.");
        } else if (s.phase == State.Phase.ENDED) {
            dropHeart(p);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = State.get(p.server);
        if (!p.getUUID().equals(s.incursor)) return;
        if (s.phase == State.Phase.ENDED) {
            dropHeart(p);
        } else if (s.phase == State.Phase.INCURSION && p.server.isDedicatedServer()) {
            if (s.graceUsed) {
                beam(p);
                revert(p.server, "O incursor saiu de novo. O coração retornou à árvore.");
            } else {
                s.graceUsed = true;
                s.offlineTicks = 0;
                s.setDirty();
                say(p.server, "O incursor caiu. Ele tem " + Doomsday.GRACE_SECONDS.get() + " s para voltar.");
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        State s = State.get(p.server);
        if (p.getUUID().equals(s.incursor)) s.offlineTicks = 0;
        p.setGlowingTag(s.phase != State.Phase.REBORN && p.getUUID().equals(s.incursor));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("doomsday").requires(c -> c.hasPermission(2));
        root.then(Commands.literal("valhalla").executes(c -> {
            Valhalla.send(c.getSource().getPlayerOrException());
            return 1;
        }));
        root.then(Commands.literal("construir").executes(c -> {
            Valhalla.build(c.getSource().getServer());
            return 1;
        }));
        root.then(Commands.literal("reverter").executes(c -> {
            revert(c.getSource().getServer(), "Um administrador restaurou a existência.");
            return 1;
        }));
        e.getDispatcher().register(root);
    }
}
