package com.pumpkin1zz.partylink.api.event;

import com.pumpkin1zz.partylink.core.event.PartyDomainEvent;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/**
 * 公共事件在服务端提交后发布。监听者可通过事件所属服务器查询最新的只读视图。
 */
public final class PartyEvents {
    public abstract static class Change<T extends PartyDomainEvent> extends Event {
        private final MinecraftServer server;
        private final T change;

        protected Change(MinecraftServer server, T change) {
            this.server = server;
            this.change = change;
        }

        public MinecraftServer server() {
            return server;
        }

        public T change() {
            return change;
        }
    }

    public static final class Created extends Change<PartyDomainEvent.PartyCreated> {
        public Created(MinecraftServer server, PartyDomainEvent.PartyCreated change) {
            super(server, change);
        }
    }

    public static final class MemberJoined extends Change<PartyDomainEvent.MemberJoined> {
        public MemberJoined(MinecraftServer server, PartyDomainEvent.MemberJoined change) {
            super(server, change);
        }
    }

    public static final class MemberLeft extends Change<PartyDomainEvent.MemberLeft> {
        public MemberLeft(MinecraftServer server, PartyDomainEvent.MemberLeft change) {
            super(server, change);
        }
    }

    public static final class LeaderChanged extends Change<PartyDomainEvent.LeaderChanged> {
        public LeaderChanged(MinecraftServer server, PartyDomainEvent.LeaderChanged change) {
            super(server, change);
        }
    }

    public static final class Disbanded extends Change<PartyDomainEvent.PartyDisbanded> {
        public Disbanded(MinecraftServer server, PartyDomainEvent.PartyDisbanded change) {
            super(server, change);
        }
    }
}
