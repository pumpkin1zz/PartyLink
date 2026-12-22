package com.pumpkin1zz.partylink.core;

import com.pumpkin1zz.partylink.core.event.PartyDomainEvent;

import java.util.List;

/**
 * 一次领域操作的结果。失败只携带原因，成功事件按发生顺序冻结，调用方统一处理副作用。
 */
public record PartyResult<T>(T value, PartyFailure failure, List<PartyDomainEvent> events) {
    public PartyResult {
        events = List.copyOf(events);
    }

    public boolean success() {
        return failure == null;
    }

    public static <T> PartyResult<T> fail(PartyFailure failure) {
        return new PartyResult<>(null, failure, List.of());
    }

    public static <T> PartyResult<T> ok(T value, PartyDomainEvent... events) {
        return new PartyResult<>(value, null, List.of(events));
    }
}
