package fr.mr1dridri.noel.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accès aux sélecteurs d'objectifs pour le Grinch (qui fuit) et les bonshommes de neige (qui visent les joueurs). */
@Mixin(Mob.class)
public interface MobAccessor {
    @Accessor("goalSelector")
    GoalSelector noelmod$getGoalSelector();

    @Accessor("targetSelector")
    GoalSelector noelmod$getTargetSelector();
}
