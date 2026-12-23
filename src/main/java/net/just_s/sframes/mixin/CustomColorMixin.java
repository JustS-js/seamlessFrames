package net.just_s.sframes.mixin;

import net.just_s.sframes.SFramesMod;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.TeamColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

@Mixin(ServerLevel.class)
public class CustomColorMixin {
    @Inject(at=@At("TAIL"), method = "addNewPlayer")
    private void sframes$sendInitialColorPacket(ServerPlayer player, CallbackInfo ci) {
        if (!player.getAttachedOrElse(SFramesMod.HAS_COLOR_ATTACHMENT, false)) return;

        PlayerTeam team = SFramesMod.getTeam();
        TeamColor baseColor = team.getColor().orElse(TeamColor.WHITE);

        team.setColor(Optional.of(player.getAttachedOrElse(SFramesMod.COLOR_ATTACHMENT, SFramesMod.CONFIG.getData().baseColor())));
        ClientboundSetPlayerTeamPacket packet = ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, false);
        team.setColor(Optional.of(baseColor));

        SFramesMod.sendPacket(player, packet);
    }
}
