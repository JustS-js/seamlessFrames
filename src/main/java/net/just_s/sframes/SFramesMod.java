package net.just_s.sframes;

import com.google.common.collect.Lists;
import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.just_s.sframes.mixin.AccessDataTrackerEntries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SFramesMod implements ModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("sframes");
	public static final Config CONFIG = new Config();
	protected static final String TEAM_NAME = "SeamlessFramesInternalScoreboardTeam";
	protected static PlayerTeam TEAM;

	public static final AttachmentType<TeamColor> COLOR_ATTACHMENT;
	public static final AttachmentType<Boolean> HAS_COLOR_ATTACHMENT;

	static {
		AttachmentRegistry.Builder<TeamColor> colorBuilder = AttachmentRegistry.builder();
		COLOR_ATTACHMENT = colorBuilder
				.copyOnDeath()
				.initializer(() -> TeamColor.WHITE)
				.persistent(TeamColor.CODEC)
				.buildAndRegister(Identifier.fromNamespaceAndPath("sframes", "color"));
		AttachmentRegistry.Builder<Boolean> hasColorBuilder = AttachmentRegistry.builder();
		HAS_COLOR_ATTACHMENT = hasColorBuilder
				.copyOnDeath()
				.initializer(() -> false)
				.persistent(Codec.BOOL)
				.buildAndRegister(Identifier.fromNamespaceAndPath("sframes", "has_color"));
	}

	@Override
	public void onInitialize() {
		LOGGER.info("Seamless Frames loaded successfully!");
		CONFIG.load();
		CommandRegistrationCallback.EVENT.register(FrameCommand::register);
		ServerLifecycleEvents.SERVER_STARTED.register(
				server -> {
					PlayerTeam team = server.getScoreboard().getPlayerTeam(TEAM_NAME);
					if (team == null) {
						team = server.getScoreboard().addPlayerTeam(TEAM_NAME);
					}
                    team.setColor(Optional.of(SFramesMod.CONFIG.getData().baseColor()));
					TEAM = team;
				}
		);
	}

	public static PlayerTeam getTeam() {
		if (TEAM == null) {
			LOGGER.error("Could not obtain SFrames Team instance. Something is wrong, report this.");
			throw new IllegalStateException("Could not obtain SFrames Team instance");
		}
		return TEAM;
	}

	public static void addFrameToTeam(ItemFrame itemFrame) {
		MinecraftServer server = itemFrame.level().getServer();
		if (server == null) {
			return;
		}
		server.getScoreboard().addPlayerToTeam(itemFrame.getScoreboardName(), getTeam());
		itemFrame.addTag(TEAM_NAME);
	}

	public static void removeFrameFromTeam(ItemFrame itemFrame) {
		MinecraftServer server = itemFrame.level().getServer();
		if (server == null) {
			return;
		}
		server.getScoreboard().removePlayerFromTeam(itemFrame.getScoreboardName(), getTeam());
		itemFrame.removeTag(TEAM_NAME);
	}

	public static boolean isFrameInTeam(ItemFrame itemFrame) {
		return getTeam().equals(itemFrame.getTeam()) || itemFrame.entityTags().contains(TEAM_NAME);
	}

	public static void sendPacket(ServerPlayer player, Packet<?> packet) {
		player.connection.send(packet);
	}

	public static void sendPackets(List<ServerPlayer> players, Packet<?> packet) {
		for (ServerPlayer player : players) {
			player.connection.send(packet);
		}
	}

	public static boolean shouldGlow(ItemFrame frame) {
		return isFrameInTeam(frame) && frame.getItem().isEmpty() && CONFIG.getData().radiusOfGlowing() > -1;
	}

	public static List<ServerPlayer> getPlayersNearby(ItemFrame itemFrame) {
		return (List<ServerPlayer>)(Object)itemFrame.level().getEntities(
                (Entity) null,
				new AABB(
						itemFrame.position().add(
								SFramesMod.CONFIG.getData().radiusOfGlowing() + 1,
								SFramesMod.CONFIG.getData().radiusOfGlowing() + 1,
								SFramesMod.CONFIG.getData().radiusOfGlowing() + 1
						),
						itemFrame.position().add(
								-1 * SFramesMod.CONFIG.getData().radiusOfGlowing(),
								-1 * SFramesMod.CONFIG.getData().radiusOfGlowing(),
								-1 * SFramesMod.CONFIG.getData().radiusOfGlowing()
						)
				),
				entity -> entity instanceof ServerPlayer
		);
	}

	public static ClientboundSetPlayerTeamPacket generateColorPacket(ServerPlayer player) {
		PlayerTeam team = getTeam();
		TeamColor baseColor = team.getColor().orElse(TeamColor.WHITE);
		team.setColor(Optional.of(player.getAttachedOrElse(COLOR_ATTACHMENT, baseColor)));
		ClientboundSetPlayerTeamPacket packet = ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, false);
		team.setColor(Optional.of(baseColor));
		return packet;
	}

	public static ClientboundSetEntityDataPacket generateGlowPacket(ItemFrame frame, boolean shouldGlow) {
		SynchedEntityData tracker = frame.getEntityData();
		List<SynchedEntityData.DataItem<?>> trackedValues = getAllEntries(tracker);
		List<SynchedEntityData.DataValue<?>> serializedEntryList = new ArrayList<>();
		boolean wasModified = false;
		for (SynchedEntityData.DataItem<?> entry : trackedValues) {
			if (entry.getValue().getClass() == Byte.class && !wasModified) {
				SynchedEntityData.DataItem<Byte> byteEntry = (SynchedEntityData.DataItem<Byte>) entry;
				if (shouldGlow)
					byteEntry.setValue((byte) ((byte)entry.getValue() | 1 << 6));
				else
					byteEntry.setValue((byte) ((byte)entry.getValue() & ~(1 << 6)));
				wasModified = true;
			}
			serializedEntryList.add(entry.value());
		}

		return new ClientboundSetEntityDataPacket(frame.getId(), serializedEntryList);
	}

	@Nullable
	private static List<SynchedEntityData.DataItem<?>> getAllEntries(SynchedEntityData tracker) {
		List<SynchedEntityData.DataItem<?>> list = Lists.newArrayList();

		for (SynchedEntityData.DataItem entry : ((AccessDataTrackerEntries)tracker).getItemsById()) {
			list.add(new SynchedEntityData.DataItem(entry.getAccessor(), entry.getAccessor().serializer().copy(entry.getValue())));
		}

		return list.isEmpty() ? null : list;
	}
}
