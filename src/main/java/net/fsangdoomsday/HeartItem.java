package net.fsangdoomsday;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public class HeartItem extends Item {
    public HeartItem(Properties p) { super(p); }

    /** Coracao perdido no vazio vira um nucleo morto na arvore. */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity e) {
        if (!(e.level() instanceof ServerLevel level) || e.getY() > level.getMinBuildHeight() - 20) return false;
        State s = State.get(level.getServer());
        if (s.phase == State.Phase.ENDED && s.core != null) {
            level.getServer().getLevel(Incursion.VALHALLA)
                    .setBlockAndUpdate(s.core, Doomsday.DEAD_CORE.get().defaultBlockState());
        }
        e.discard();
        return true;
    }

    /** Pos-incursao: usar o coracao junto ao nucleo da arvore restaura tudo. */
    @Override
    public InteractionResult useOn(UseOnContext c) {
        if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        State s = State.get(level.getServer());
        if (s.phase != State.Phase.ENDED || level.dimension() != Incursion.VALHALLA
                || s.core == null || !c.getClickedPos().closerThan(s.core, 4)) return InteractionResult.PASS;
        c.getItemInHand().shrink(1);
        Incursion.revert(level.getServer(), "O coração voltou à árvore. A existência foi restaurada.");
        return InteractionResult.CONSUME;
    }
}
