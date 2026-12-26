package com.pumpkin1zz.partylink.server.command;

import static com.pumpkin1zz.partylink.core.PartyFailure.*;

import static net.minecraft.commands.Commands.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.pumpkin1zz.partylink.core.*;
import com.pumpkin1zz.partylink.core.model.*;
import com.pumpkin1zz.partylink.server.PartyServerRuntime;

import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;

import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * 命令只解析外部输入。离线成员按存档名匹配，遇到多个候选不代替操作者选择。
 */
public record PartyCommands(Supplier<PartyServerRuntime> runtime) {
    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = literal("party");
        for (String key : List.of("create", "leave", "disband", "info")) {
            root.then(literal(key).executes(c -> run(c.getSource(), key, "")));
        }
        for (String key : List.of("invite", "accept", "decline", "kick", "promote")) {
            var node = literal(key);
            if (respond(key)) {
                node.executes(c -> run(c.getSource(), key, ""));
            }
            node.then(
                    argument("player", StringArgumentType.word())
                            .suggests(
                                    (c, b) ->
                                            SharedSuggestionProvider.suggest(
                                                    names(c.getSource(), key), b))
                            .executes(
                                    c ->
                                            run(
                                                    c.getSource(),
                                                    key,
                                                    StringArgumentType.getString(c, "player"))));
            root.then(node);
        }
        var admin = literal("admin").requires(hasPermission(LEVEL_GAMEMASTERS));
        for (String key : List.of("transfer", "disband")) {
            var member = argument("member", StringArgumentType.word());
            member.suggests(
                    (context, builder) ->
                            SharedSuggestionProvider.suggest(
                                    members().map(PartyMemberRecord::lastKnownName), builder));
            member.executes(
                    context ->
                            admin(
                                    context.getSource(),
                                    key,
                                    StringArgumentType.getString(context, "member")));
            admin.then(literal(key).then(member));
        }
        dispatcher.register(root.then(admin));
    }

    private int admin(CommandSourceStack source, String key, String name) {
        var targets = members().filter(m -> m.lastKnownName().equalsIgnoreCase(name)).toList();
        if (targets.size() != 1) {
            return feedback(source, PartyResult.fail(TARGET_NOT_IN_PARTY), key);
        }
        var result = runtime.get().admin(targets.getFirst().playerId(), key.equals("transfer"));
        return feedback(source, result, key);
    }

    private boolean respond(String key) {
        return key.equals("accept") || key.equals("decline");
    }

    private Stream<PartyMemberRecord> members() {
        return runtime.get().parties().stream().flatMap(p -> p.members().stream());
    }

    private Stream<String> names(CommandSourceStack source, String key)
            throws CommandSyntaxException {
        var id = source.getPlayerOrException().getUUID();
        if (respond(key)) {
            return runtime.get().invitations(id).stream().map(PartySnapshot::leaderName);
        }
        if (key.equals("invite")) {
            return Arrays.stream(source.getServer().getPlayerList().getPlayerNamesArray());
        }
        return runtime.get().party(id).stream()
                .flatMap(p -> p.members().stream())
                .map(PartyMemberRecord::lastKnownName);
    }

    private int run(CommandSourceStack source, String key, String name)
            throws CommandSyntaxException {
        var r = runtime.get();
        var player = source.getPlayerOrException();
        var id = player.getUUID();
        UUID target = id;
        if (key.equals("info")) {
            if (r.party(id).isEmpty()) {
                return feedback(source, PartyResult.fail(NOT_IN_PARTY), key);
            }
            source.sendSuccess(() -> r.info(id), false);
            return 1;
        }
        if (respond(key)) {
            var pending =
                    r.invitations(id).stream()
                            .filter(p -> name.isEmpty() || p.leaderName().equalsIgnoreCase(name))
                            .toList();
            if (pending.size() != 1) {
                return feedback(
                        source,
                        PartyResult.fail(
                                pending.isEmpty() ? INVITE_EXPIRED_OR_MISSING : SPECIFY_LEADER),
                        key);
            }
            target = pending.getFirst().partyId().value();
        } else if (key.equals("invite")) {
            var other = source.getServer().getPlayerList().getPlayerByName(name);
            if (other == null) {
                return feedback(source, PartyResult.fail(TARGET_OFFLINE), key);
            }
            target = other.getUUID();
        } else if (!name.isEmpty()) {
            var matches =
                    r.party(id).stream()
                            .flatMap(p -> p.members().stream())
                            .filter(m -> m.lastKnownName().equalsIgnoreCase(name))
                            .toList();
            if (matches.size() != 1) {
                return feedback(source, PartyResult.fail(TARGET_NOT_IN_PARTY), key);
            }
            target = matches.getFirst().playerId();
        }
        return feedback(source, r.execute(player, key, target), key);
    }

    private int feedback(CommandSourceStack source, PartyResult<?> result, String key) {
        if (!result.success()) {
            source.sendFailure(Component.translatable("rps." + result.failure()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("rps.done." + key), false);
        return 1;
    }
}
