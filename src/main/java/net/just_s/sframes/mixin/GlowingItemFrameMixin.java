package net.just_s.sframes.mixin;

import net.just_s.sframes.SFramesMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GlowItemFrame.class)
public class GlowingItemFrameMixin {
    @Inject(at = @At("TAIL"), method = "getFrameItemStack", cancellable = true)
    private void sframes$onDroppingAsItem(CallbackInfoReturnable<ItemStack> cir) {
        // If players can't fix item frames with leather, we should drop vanilla frames
        if (!SFramesMod.CONFIG.getData().fixWithLeather()) return;

        ItemFrame itemFrame = ((ItemFrame)(Object)this);
        if (!SFramesMod.isFrameInTeam(itemFrame)) return;

        ItemStack item = cir.getReturnValue();
        item.set(DataComponents.ITEM_NAME, Component.literal(SFramesMod.CONFIG.getData().invisibleGlowItemFrameName()));
        item.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);

        CompoundTag nbt = new CompoundTag();
        nbt.putBoolean("invisibleframe", true);
        item.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));

        cir.setReturnValue(item);
    }
}
