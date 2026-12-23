package net.just_s.sframes.mixin;

import net.just_s.sframes.ItemFrameScheduledPacketAccess;
import net.just_s.sframes.SFramesMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(ItemFrame.class)
public class ItemFrameMixin {
	@Inject(at = @At("HEAD"), method = "hurtServer", cancellable = true)
	private void sframes$onItemFrameDamageWithTool(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir) {
		Entity attacker = source.getEntity();
		if (attacker == null || !attacker.isAlwaysTicking() || attacker.level().isClientSide()) return;

		ServerPlayer player = (ServerPlayer) attacker;
		ItemStack itemStackInHand = player.getInventory().getItem(player.getInventory().getSelectedSlot());

		if (itemStackInHand.is(Items.SHEARS) && this.applyShears(itemStackInHand, player)) {
			cir.setReturnValue(true);
		} else if (itemStackInHand.is(Items.LEATHER) && this.applyLeather(itemStackInHand, player)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(at = @At("RETURN"), method = "interact")
	private void sframes$onPlacingItem(Player player, InteractionHand hand, Vec3 location, CallbackInfoReturnable<InteractionResult> cir) {
		updateState();
	}

	@Inject(at = @At("RETURN"), method = "dropItem(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Z)V")
	private void sframes$onDroppingHoldingItem(ServerLevel level, Entity causedBy, boolean withFrame, CallbackInfo ci) {
		updateState();
	}

	@Inject(at = @At("TAIL"), method = "getFrameItemStack", cancellable = true)
	private void sframes$onDroppingAsItem(CallbackInfoReturnable<ItemStack> cir) {
		// If players can't fix item frames with leather, we should drop vanilla frames
		if (!SFramesMod.CONFIG.getData().fixWithLeather()) return;

		ItemFrame itemFrame = ((ItemFrame)(Object)this);
		if (!SFramesMod.isFrameInTeam(itemFrame)) return;

		ItemStack item = cir.getReturnValue();
		item.set(DataComponents.ITEM_NAME, Component.literal(SFramesMod.CONFIG.getData().invisibleItemFrameName()));
		item.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);

		CompoundTag nbt = new CompoundTag();
		nbt.putBoolean("invisibleframe", true);
		item.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));

		cir.setReturnValue(item);
	}

	@Unique
	private void updateState() {
		ItemFrame itemFrame = ((ItemFrame)(Object)this);
		if (!SFramesMod.isFrameInTeam(itemFrame)) return;

		itemFrame.setInvisible(!itemFrame.getItem().isEmpty());

		if (SFramesMod.CONFIG.getData().clientSideGlowing()) {
			((ItemFrameScheduledPacketAccess)itemFrame).sframes$shedulePacket();
		} else {
			itemFrame.setGlowingTag(SFramesMod.shouldGlow(itemFrame));
		}
	}

	@Unique
	private boolean applyShears(ItemStack itemStackInHand, ServerPlayer player) {
		ItemFrame itemFrame = (ItemFrame)(Object)this;

		if (SFramesMod.isFrameInTeam(itemFrame)) return false;

		SFramesMod.addFrameToTeam(itemFrame);

		itemFrame.level().playSound(
				null,
				itemFrame.getPos(),
				SoundEvents.SNOW_GOLEM_SHEAR,
				SoundSource.NEUTRAL,
				1f,
				1.5f
		);

		SFramesMod.sendPacket(player, new ClientboundLevelParticlesPacket(
				ParticleTypes.CLOUD,
				false,
				true,
				itemFrame.getX(),
				itemFrame.getY(),
				itemFrame.getZ(),
				0f,
				0f,
				0f,
				0.1f,
				3
		));

		if (SFramesMod.CONFIG.getData().doShearsBreak()) {
			itemStackInHand.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		}

		itemFrame.setGlowingTag(!SFramesMod.CONFIG.getData().clientSideGlowing() && SFramesMod.shouldGlow(itemFrame));
		itemFrame.setInvisible(!itemFrame.getItem().isEmpty());
		SFramesMod.sendPackets(SFramesMod.getPlayersNearby(itemFrame), SFramesMod.generateGlowPacket(itemFrame, false));

		return true;
	}

	@Unique
	private boolean applyLeather(ItemStack itemStackInHand, ServerPlayer player) {
		ItemFrame itemFrame = (ItemFrame)(Object)this;

		if (!SFramesMod.CONFIG.getData().fixWithLeather()) return false;
		if (!SFramesMod.isFrameInTeam(itemFrame)) return false;

		SFramesMod.removeFrameFromTeam(itemFrame);

		itemFrame.level().playSound(
				null,
				itemFrame.getPos(),
				SoundEvents.ITEM_FRAME_PLACE,
				SoundSource.NEUTRAL,
				1f,
				1.5f
		);

		itemStackInHand.consume(1, player);

		itemFrame.setGlowingTag(false);
		itemFrame.setInvisible(false);
		SFramesMod.sendPackets(SFramesMod.getPlayersNearby(itemFrame), SFramesMod.generateGlowPacket(itemFrame, false));

		return true;
	}
}
