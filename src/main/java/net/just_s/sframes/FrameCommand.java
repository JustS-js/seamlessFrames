package net.just_s.sframes;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.TeamColorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.scores.TeamColor;

import java.util.Objects;
import java.util.Optional;

public class FrameCommand {
    public static final PermissionCheck PERMISSION_CHECK = new PermissionCheck.Require(Permissions.COMMANDS_ADMIN);

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext commandRegistryAccess, Commands.CommandSelection registrationEnvironment) {
        dispatcher.register(
                Commands.literal("sframes").
                        then(
                                Commands.literal("color").
                                        executes(
                                                (context) -> executeShow(context.getSource(), "color", null)
                                        ).
                                        then(
                                                Commands.argument("value", TeamColorArgument.teamColor()).executes(
                                                (context) -> executeColor(context.getSource(), TeamColorArgument.getTeamColor(context, "value")))
                                )
                        ).
                        then(
                                Commands.literal("baseColor").requires(Commands.hasPermission(PERMISSION_CHECK)).
                                        executes(
                                                (context) -> executeShow(context.getSource(), "baseColor", SFramesMod.CONFIG.getData().baseColor())
                                        ).
                                        then(
                                                Commands.argument("value", TeamColorArgument.teamColor()).executes(
                                                (context) -> executeBaseColor(context.getSource(), TeamColorArgument.getTeamColor(context, "value")))
                                )
                        ).
                        then(
                                Commands.literal("radius").requires(Commands.hasPermission(PERMISSION_CHECK)).
                                        executes(
                                                (context) -> executeShow(context.getSource(), "radius", SFramesMod.CONFIG.getData().radiusOfGlowing())
                                        ).
                                        then(
                                                Commands.argument("value", IntegerArgumentType.integer(-1, 128)).executes(
                                                (context) -> executeRadius(context.getSource(), IntegerArgumentType.getInteger(context, "value")))
                                )
                        ).
                        then(
                                Commands.literal("doShearsBreak").requires(Commands.hasPermission(PERMISSION_CHECK)).
                                        executes(
                                                (context) -> executeShow(context.getSource(), "doShearsBreak", SFramesMod.CONFIG.getData().doShearsBreak())
                                        ).
                                        then(
                                                Commands.argument("value", BoolArgumentType.bool()).executes(
                                                (context) -> executeDoShearsBreak(context.getSource(), BoolArgumentType.getBool(context, "value")))
                                )
                        ).
                        then(
                                Commands.literal("doLeatherFix").requires(Commands.hasPermission(PERMISSION_CHECK)).
                                        executes(
                                                (context) -> executeShow(context.getSource(), "doLeatherFix", SFramesMod.CONFIG.getData().fixWithLeather())
                                        ).
                                        then(
                                                Commands.argument("value", BoolArgumentType.bool()).executes(
                                                (context) -> executeDoLeatherFix(context.getSource(), BoolArgumentType.getBool(context, "value")))
                                )
                        ).
                        then(
                                Commands.literal("clientSideGlowing").requires(Commands.hasPermission(PERMISSION_CHECK)).
                                        executes(
                                                (context) -> executeShow(context.getSource(), "clientSideGlowing", SFramesMod.CONFIG.getData().clientSideGlowing())
                                        ).
                                        then(
                                                Commands.argument("value", BoolArgumentType.bool()).executes(
                                                (context) -> executeClientSideGlowing(context.getSource(), BoolArgumentType.getBool(context, "value")))
                                )
                        )
        );

    }

    private static int executeShow(CommandSourceStack commandSource, String name, Object value) {
        String strValue = null;
        if (value instanceof Boolean) {
            strValue = (boolean) value ? "§6" + value : "§c" + value;
        }
        if (value instanceof Integer) {
            strValue = "§6" + value;
        }
        if (Objects.equals(name, "color")) {
            if (commandSource.getPlayer() == null) return 0;
            ServerPlayer player = commandSource.getPlayer();
            if (player.getAttachedOrElse(SFramesMod.HAS_COLOR_ATTACHMENT, false)) {
                TeamColor color = player.getAttachedOrElse(SFramesMod.COLOR_ATTACHMENT, SFramesMod.CONFIG.getData().baseColor());
                strValue = color.textColor() + color.getSerializedName();
            } else {
                strValue = ChatFormatting.WHITE + "not specified";
            }
        }
        if (Objects.equals(name, "baseColor")) {
            strValue = value.toString() + ((TeamColor)value).getSerializedName();
        }
        commandSource.getPlayer().sendSystemMessage(Component.literal("§6[§aSFrames§6] §2value of §b" + name + "§2 > " + strValue));
        return 1;
    }

    private static int executeColor(CommandSourceStack commandSource, TeamColor color) {
        ServerPlayer player = commandSource.getPlayer();
        if (player == null) return 0;
        player.setAttached(SFramesMod.COLOR_ATTACHMENT, color);
        player.setAttached(SFramesMod.HAS_COLOR_ATTACHMENT, true);

        SFramesMod.sendPacket(player, SFramesMod.generateColorPacket(player));
        executeShow(commandSource, "color", color);
        SFramesMod.CONFIG.dump();
        return 1;
    }

    private static int executeBaseColor(CommandSourceStack commandSource, TeamColor color) {
        SFramesMod.CONFIG.setData(
                color,
                SFramesMod.CONFIG.getData().radiusOfGlowing(),
                SFramesMod.CONFIG.getData().clientSideGlowing(),
                SFramesMod.CONFIG.getData().doShearsBreak(),
                SFramesMod.CONFIG.getData().fixWithLeather()
        );
        SFramesMod.getTeam().setColor(Optional.of(color));
        executeShow(commandSource, "baseColor", color);
        SFramesMod.CONFIG.dump();
        return 1;
    }

    private static int executeRadius(CommandSourceStack commandSource, int value) {
        SFramesMod.CONFIG.setData(
                SFramesMod.CONFIG.getData().baseColor(),
                value,
                SFramesMod.CONFIG.getData().clientSideGlowing(),
                SFramesMod.CONFIG.getData().doShearsBreak(),
                SFramesMod.CONFIG.getData().fixWithLeather()
        );
        executeShow(commandSource, "radius", value);
        SFramesMod.CONFIG.dump();
        return 1;
    }

    private static int executeClientSideGlowing(CommandSourceStack commandSource, boolean value) {
        SFramesMod.CONFIG.setData(
                SFramesMod.CONFIG.getData().baseColor(),
                SFramesMod.CONFIG.getData().radiusOfGlowing(),
                value,
                SFramesMod.CONFIG.getData().doShearsBreak(),
                SFramesMod.CONFIG.getData().fixWithLeather()
        );
        executeShow(commandSource, "clientSideGlowing", value);
        SFramesMod.CONFIG.dump();
        return 1;
    }

    private static int executeDoShearsBreak(CommandSourceStack commandSource, boolean value) {
        SFramesMod.CONFIG.setData(
                SFramesMod.CONFIG.getData().baseColor(),
                SFramesMod.CONFIG.getData().radiusOfGlowing(),
                SFramesMod.CONFIG.getData().clientSideGlowing(),
                value,
                SFramesMod.CONFIG.getData().fixWithLeather()
        );
        executeShow(commandSource, "doShearsBreak", value);
        SFramesMod.CONFIG.dump();
        return 1;
    }

    private static int executeDoLeatherFix(CommandSourceStack commandSource, boolean value) {
        SFramesMod.CONFIG.setData(
                SFramesMod.CONFIG.getData().baseColor(),
                SFramesMod.CONFIG.getData().radiusOfGlowing(),
                SFramesMod.CONFIG.getData().clientSideGlowing(),
                SFramesMod.CONFIG.getData().doShearsBreak(),
                value
        );
        executeShow(commandSource, "doLeatherFix", value);
        SFramesMod.CONFIG.dump();
        return 1;
    }
}
