package com.tothework.chat.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;

/** 재동기화 신호는 이 서버에 붙은 사용자 모두에게, 개인 큐로만 간다. 한 명에게 실패해도 나머지는 받는다. */
@ExtendWith(MockitoExtension.class)
class ChatResyncNotifierTest {

    @Mock private SimpUserRegistry userRegistry;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @InjectMocks private ChatResyncNotifier notifier;

    @Test
    void everyConnectedUserGetsTheSignalOnTheirPersonalQueue() {
        Set<SimpUser> connected = users("10", "11");
        when(userRegistry.getUsers()).thenReturn(connected);

        int notified = notifier.notifyConnectedUsers(ChatResyncSignal.REDIS_RESUBSCRIBED);

        assertThat(notified).isEqualTo(2);
        ChatResyncSignal signal = new ChatResyncSignal(ChatResyncSignal.REDIS_RESUBSCRIBED);
        verify(messagingTemplate).convertAndSendToUser("10", "/queue/chat-sync", signal);
        verify(messagingTemplate).convertAndSendToUser("11", "/queue/chat-sync", signal);
    }

    @Test
    void oneFailedSendDoesNotStopTheOthers() {
        Set<SimpUser> connected = users("10", "11");
        when(userRegistry.getUsers()).thenReturn(connected);
        doThrow(new MessagingException("세션이 막 닫혔다")).when(messagingTemplate)
                .convertAndSendToUser(eq("10"), any(), any());

        int notified = notifier.notifyConnectedUsers(ChatResyncSignal.REDIS_RESUBSCRIBED);

        assertThat(notified).isEqualTo(1);
        verify(messagingTemplate).convertAndSendToUser(eq("11"), eq("/queue/chat-sync"), any());
    }

    @Test
    void nobodyConnectedMeansNothingIsSent() {
        when(userRegistry.getUsers()).thenReturn(Set.of());

        assertThat(notifier.notifyConnectedUsers(ChatResyncSignal.REDIS_RESUBSCRIBED)).isZero();
    }

    private static Set<SimpUser> users(String... names) {
        Set<SimpUser> users = new LinkedHashSet<>();
        for (String name : List.of(names)) {
            SimpUser user = mock(SimpUser.class);
            when(user.getName()).thenReturn(name);
            users.add(user);
        }
        return users;
    }
}
