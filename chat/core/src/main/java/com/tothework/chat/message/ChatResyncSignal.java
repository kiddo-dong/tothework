package com.tothework.chat.message;

/**
 * "실시간으로 놓친 것이 있을 수 있으니 조회로 다시 맞추라"는 신호. 메시지 자체는 싣지 않는다. 받은 클라이언트는
 * 화면에 있던 범위를 REST 조회로 다시 읽는다(새 메시지와 수정·삭제가 함께 맞춰진다).
 *
 * @param reason 보낸 이유. 지금은 {@link #REDIS_RESUBSCRIBED} 하나다.
 */
public record ChatResyncSignal(String reason) {

    /** 이 서버의 Redis 구독이 (다시) 확정됐다. 그 전까지 발행된 이벤트는 이 서버에 오지 않았을 수 있다. */
    public static final String REDIS_RESUBSCRIBED = "REDIS_RESUBSCRIBED";
}
