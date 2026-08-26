package com.tibelian.chat.service;

import com.tibelian.chat.domain.model.ChatMessageDto;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class MessageGatewayService {
    private final SimpMessagingTemplate template;

    public MessageGatewayService(SimpMessagingTemplate template) {
        this.template = template;
    }

    public void sendToConversation(UUID conversationId, ChatMessageDto msg) {
        template.convertAndSend("/topic/conversation." + conversationId, msg);
    }

    public void sendToUser(String username, ChatMessageDto msg) {
        template.convertAndSendToUser(username, "/queue/messages", msg);
    }
}
