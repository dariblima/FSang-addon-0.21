package net.fsangdoomsday;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Pergaminho, pedestal, nucleo morto e poderes do Criador. */
public class Extras {
    private static boolean isCreator(ServerPlayer p) {
        State s = State.get(p.server);
        return s.phase == State.Phase.REBORN && p.getUUID().equals(s.incursor);
    }

    private record Cast(Vec3 pos, ResourceKey<Level> dim, int end) {}

    private static final Map<UUID, Cast> CASTS = new HashMap<>();

    private static void interrupt(ServerPlayer p) {
        if (CASTS.remove(p.getUUID()) != null) {
            p.displayClientMessage(Component.literal("A leitura foi interrompida."), false);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) interrupt(p);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Cast c = CASTS.get(p.getUUID());
        if (c == null) return;
        boolean holding = p.getMainHandItem().is(Doomsday.SCROLL.get())
                || p.getOffhandItem().is(Doomsday.SCROLL.get());
        if (!p.isAlive() || !holding || p.level().dimension() != c.dim() || p.position().distanceTo(c.pos()) > 0.5) {
            interrupt(p);
        } else if (p.server.getTickCount() >= c.end()) {
            CASTS.remove(p.getUUID());
            p.getCooldowns().addCooldown(Doomsday.SCROLL.get(), Doomsday.COOLDOWN_SECONDS.get() * 20);
            travel(p);
        }
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = e.getItemStack();
        if (stack.is(Doomsday.SCROLL.get())) {
            if (!p.getCooldowns().isOnCooldown(stack.getItem()) && !CASTS.containsKey(p.getUUID())) {
                CASTS.put(p.getUUID(), new Cast(p.position(), p.level().dimension(),
                        p.server.getTickCount() + Doomsday.CAST_SECONDS.get() * 20));
                p.displayClientMessage(Component.literal("Lendo o pergaminho... não se mova."), false);
            }
        } else if (stack.is(Doomsday.BOOK.get())) {
            book(p);
        } else {
            return;
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    /** Alterna entre Valhalla e o mundo atual, respeitando selos. */
    private static void travel(ServerPlayer p) {
        State s = State.get(p.server);
        if (p.level().dimension() != Incursion.VALHALLA) {
            Valhalla.send(p);
            return;
        }
        boolean trapped = Doomsday.TRAP.get() && s.phase == State.Phase.INCURSION && p.getUUID().equals(s.incursor);
        if (s.phase == State.Phase.REBORN) {
            Valhalla.toBelico(p);
        } else if (trapped || Incursion.sealed(s, Level.OVERWORLD)) {
            p.displayClientMessage(Component.literal("O caminho está selado."), false);
        } else {
            var spawn = p.server.overworld().getSharedSpawnPos();
            p.teleportTo(p.server.overworld(), spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5, 0, 0);
        }
    }

    @SubscribeEvent
    public static void onPedestal(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!e.getLevel().getBlockState(e.getPos()).is(Doomsday.PEDESTAL.get())) return;
        State s = State.get(p.server);
        if (s.phase != State.Phase.INCURSION || !p.getUUID().equals(s.incursor)
                || s.ticks < Doomsday.ORDER.get().size() * Doomsday.SEAL_SECONDS.get() * 20) return;
        s.phase = State.Phase.REBORN;
        s.setDirty();
        p.setGlowingTag(false);
        Valhalla.pedestal(p.server, false);
        p.getInventory().add(new ItemStack(Doomsday.BOOK.get()));
        Incursion.say(p.server, "O Mundo Bélico nasceu. " + p.getGameProfile().getName() + " é o Criador.");
        for (ServerPlayer other : p.server.getPlayerList().getPlayers()) Valhalla.toBelico(other);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !e.getState().is(Doomsday.DEAD_CORE.get())) return;
        if (State.get(p.server).phase != State.Phase.ENDED) return;
        ItemEntity heart = new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(),
                new ItemStack(Doomsday.HEART.get()));
        heart.setUnlimitedLifetime();
        heart.setInvulnerable(true);
        p.level().addFreshEntity(heart);
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && Doomsday.NO_KILL.get()
                && e.getSource().is(DamageTypes.GENERIC_KILL) && isCreator(p)) {
            e.setCanceled(true);
        }
    }

    private static void book(ServerPlayer p) {
        if (!isCreator(p)) {
            p.displayClientMessage(Component.literal("O livro não responde a você."), false);
            return;
        }
        MutableComponent menu = Component.literal("Molde a realidade: ");
        for (String cmd : new String[]{"dia", "noite", "sol", "chuva", "voar"}) {
            menu.append(Component.literal("[" + cmd + "] ").withStyle(
                    st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/criador " + cmd))));
        }
        p.displayClientMessage(menu, false);
    }

    private static void power(LiteralArgumentBuilder<CommandSourceStack> root, String name, Consumer<ServerPlayer> action) {
        root.then(Commands.literal(name).executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            if (!isCreator(p)) {
                c.getSource().sendFailure(Component.literal("Apenas o Criador."));
                return 0;
            }
            action.accept(p);
            return 1;
        }));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("criador");
        power(root, "dia", p -> p.server.overworld().setDayTime(1000));
        power(root, "noite", p -> p.server.overworld().setDayTime(13000));
        power(root, "sol", p -> p.server.overworld().setWeatherParameters(12000, 0, false, false));
        power(root, "chuva", p -> p.server.overworld().setWeatherParameters(0, 12000, true, false));
        power(root, "voar", p -> {
            p.getAbilities().mayfly = !p.getAbilities().mayfly;
            if (!p.getAbilities().mayfly) p.getAbilities().flying = false;
            p.onUpdateAbilities();
        });
        e.getDispatcher().register(root);
    }
}
