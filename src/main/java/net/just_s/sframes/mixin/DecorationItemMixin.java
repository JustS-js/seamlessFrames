package net.just_s.sframes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.just_s.sframes.SFramesMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.HangingEntityItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HangingEntityItem.class)
public class DecorationItemMixin {
    @Unique
    private CompoundTag customData;

    @Inject(at = @At("HEAD"), method = "useOn")
    private void sframes$storeNbt(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack itemStack = context.getItemInHand();
        CustomData nbtComponent = itemStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        customData = nbtComponent.copyTag();
    }

    @WrapOperation(at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"), method = "useOn")
    private boolean sframes$addFrameToTeamOnSpawn(Level instance, Entity entity, Operation<Boolean> original) {
        if (entity instanceof ItemFrame && customData.getBoolean("invisibleframe").orElse(false)) {
            SFramesMod.addFrameToTeam((ItemFrame) entity);
        }

        return original.call(instance, entity);
    }
}
