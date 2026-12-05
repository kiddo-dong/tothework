package com.tothework.chat.message;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Component;

/**
 * 이 서버에 WebSocket으로 붙어 있는 사용자 모두에게 재동기화 신호를 보낸다.
 *
 * <p>실시간 전달은 Redis를 거친다. Redis가 잠깐 끊기면 그동안 발행된 이벤트는 사라지지만, 메시지는 DB에 먼저 커밋돼
 * 있다. 그래서 구독이 다시 확정된 순간에 "다시 조회하라"고 알리면 빠진 것이 채워진다. 이 신호 뒤의 이벤트는 다시
 * 실시간으로 오므로 둘 사이에 빈틈이 없다.
 *
 * <p>개인 큐({@code /user/queue/chat-sync})로 보낸다. 매장 토픽에 새 종류의 이벤트를 섞으면, 그 종류를 모르는 예전
 * 화면이 메시지로 착각해 오류가 날 수 있다. 개인 큐는 새 화면만 구독하므로 배포 순서와 상관없다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatResyncNotifier {

    /** 클라이언트가 구독하는 주소는 {@code /user/queue/chat-sync}다. 보낼 때는 {@code /user}를 뺀 이 값을 쓴다. */
    public static final String USER_DESTINATION = "/queue/chat-sync";

    private final SimpUserRegistry userRegistry;
    private final SimpMessagingTemplate messagingTemplate;

    /** 보낸 사용자 수를 돌려준다. 한 사용자의 여러 창(세션)에는 모두 간다. */
    public int notifyConnectedUsers(String reason) {
        ChatResyncSignal signal = new ChatResyncSignal(reason);
        int notified = 0;
        for (SimpUser user : userRegistry.getUsers()) {
            try {
                messagingTemplate.convertAndSendToUser(user.getName(), USER_DESTINATION, signal);
                notified++;
            } catch (RuntimeException e) {
                // 한 사람에게 실패해도 나머지에게는 보낸다. 받지 못한 사람은 다음 재연결 때 조회로 맞춰진다.
                log.warn("채팅 재동기화 신호 전송 실패 user={}", user.getName(), e);
            }
        }
        return notified;
    }
}
