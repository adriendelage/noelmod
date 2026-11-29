package fr.mr1dridri.noel.mixin;

import fr.mr1dridri.noel.Bataille;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Snowball.class)
public abstract class SnowballMixin {
    @Inject(method = "onHitEntity", at = @At("HEAD"))
    private void noelmod$onHitEntity(EntityHitResult hit, CallbackInfo ci) {
        Snowball self = (Snowball) (Object) this;
        if (!self.level().isClientSide()) {
            Bataille.touche(self, hit);
        }
    }
}
