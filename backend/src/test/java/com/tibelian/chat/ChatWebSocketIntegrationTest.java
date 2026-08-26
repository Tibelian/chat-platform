package com.tibelian.chat;

import com.tibelian.chat.domain.model.ChatMessageDto;
import com.tibelian.chat.service.ChatService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class ChatWebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    private static WebSocketStompClient stompClient;

    @MockBean
    private ChatService chatService; // mock persistence to avoid DB dependency

    @BeforeAll
    public static void setupClient() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
    }

    @AfterAll
    public static void tearDown() {
        if (stompClient != null) {
            stompClient.stop();
        }
    }

    @Test
    public void sendMessage_and_receiveOnTopic() throws Exception {
        UUID conversationId = UUID.randomUUID();
        ChatMessageDto returned = new ChatMessageDto();
        returned.setId(UUID.randomUUID());
        returned.setConversationId(conversationId);
        returned.setContent("hello world");
        returned.setSender("test-user");
        returned.setTimestamp(Instant.now());
        returned.setClientMessageId("client-1");

        when(chatService.persistMessage(ArgumentMatchers.anyString(), ArgumentMatchers.any(ChatMessageDto.class)))
                .thenReturn(returned);

        BlockingQueue<ChatMessageDto> messages = new ArrayBlockingQueue<>(1);

        String url = "ws://localhost:" + port + "/ws/websocket"; // SockJS extends path; /websocket works for raw WS
        StompSession session = stompClient.connect(url, new StompSessionHandlerAdapter() {}).get(3, TimeUnit.SECONDS);

        session.subscribe("/topic/conversation." + conversationId, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return ChatMessageDto.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                messages.add((ChatMessageDto) payload);
            }
        });

        ChatMessageDto payload = new ChatMessageDto();
        payload.setConversationId(conversationId);
        payload.setContent("hello world");
        payload.setClientMessageId("client-1");

        session.send("/app/chat.sendMessage", payload);

        ChatMessageDto received = messages.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.getContent()).isEqualTo("hello world");
        assertThat(received.getConversationId()).isEqualTo(conversationId);

        session.disconnect();
    }
}
