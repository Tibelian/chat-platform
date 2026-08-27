package com.tibelian.chat;

import com.tibelian.chat.domain.model.ChatMessageDto;
import com.tibelian.chat.service.ChatService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public class ChatWebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    private static WebSocketStompClient stompClient;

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
    public void unauthenticatedClient_cannotConnect() {
        String url = "ws://localhost:" + port + "/ws/websocket"; // SockJS extends path; /websocket works for raw WS
        assertThatThrownBy(() -> stompClient.connect(url, new StompSessionHandlerAdapter() {}).get(3, TimeUnit.SECONDS))
                .isInstanceOf(Exception.class);
    }
}
