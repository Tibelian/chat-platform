package com.tibelian.chat.api;

import com.tibelian.chat.domain.model.ChatMessageDto;
import com.tibelian.chat.service.ChatService;
import com.tibelian.chat.service.MessageGatewayService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
public class ChatController {

    private final ChatService chatService;
    private final MessageGatewayService gateway;

    public ChatController(ChatService chatService, MessageGatewayService gateway) {
        this.chatService = chatService;
        this.gateway = gateway;
    }

    @MessageMapping("/chat.sendMessage")
    public void handleSendMessage(ChatMessageDto payload, Principal principal) {
        String sender = principal != null ? principal.getName() : "anonymous";
        ChatMessageDto saved = chatService.persistMessage(sender, payload);
        if (saved != null && saved.getConversationId() != null) {
            gateway.sendToConversation(saved.getConversationId(), saved);
        }
    }
}
