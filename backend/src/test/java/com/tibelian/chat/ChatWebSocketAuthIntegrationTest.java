package com.tibelian.chat;

import com.tibelian.chat.domain.model.ChatMessageDto;
import com.tibelian.chat.service.ChatService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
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
import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class ChatWebSocketAuthIntegrationTest {

    @LocalServerPort
    private int port;

    private static WebSocketStompClient stompClient;

    @MockBean
    private ChatService chatService;

    private static final String SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @BeforeAll
    public static void setupClient() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
    }

    @AfterAll
    public static void tearDown() {
        if (stompClient != null) stompClient.stop();
    }

    @Test
    public void authenticatedClient_canSendAndReceive() throws Exception {
        UUID conversationId = UUID.randomUUID();
        ChatMessageDto returned = new ChatMessageDto();
        returned.setId(UUID.randomUUID());
        returned.setConversationId(conversationId);
        returned.setContent("secure hello");
        returned.setSender("jwt-user");
        returned.setTimestamp(Instant.now());
        returned.setClientMessageId("c1");

        when(chatService.persistMessage(ArgumentMatchers.anyString(), ArgumentMatchers.any(ChatMessageDto.class)))
                .thenReturn(returned);

        BlockingQueue<ChatMessageDto> messages = new ArrayBlockingQueue<>(1);

        // create JWT token signed with same secret as application-test.properties
        Key key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder().setSubject("jwt-user").signWith(key).compact();

        String url = "ws://localhost:" + port + "/ws/websocket";

        org.springframework.web.socket.WebSocketHttpHeaders wsHeaders = new org.springframework.web.socket.WebSocketHttpHeaders();
        wsHeaders.add(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        StompHeaders connectHeaders = new StompHeaders();

        StompSession session = stompClient.connect(url, wsHeaders, connectHeaders, new StompSessionHandlerAdapter() {}).get(5, TimeUnit.SECONDS);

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
        payload.setContent("secure hello");
        payload.setClientMessageId("c1");

        session.send("/app/chat.sendMessage", payload);

        ChatMessageDto received = messages.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.getContent()).isEqualTo("secure hello");
        assertThat(received.getConversationId()).isEqualTo(conversationId);

        session.disconnect();
    }
}
