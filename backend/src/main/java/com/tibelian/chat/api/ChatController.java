package com.tibelian.chat.api;

import com.tibelian.chat.domain.model.ChatMessageDto;
import com.tibelian.chat.service.ChatService;
import com.tibelian.chat.service.MessageGatewayService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.Map;

@Controller
public class ChatController {

    private final ChatService chatService;
    private final MessageGatewayService gateway;

    public ChatController(ChatService chatService, MessageGatewayService gateway) {
        this.chatService = chatService;
        this.gateway = gateway;
    }

    @MessageMapping("/chat.sendMessage")
    public void handleSendMessage(ChatMessageDto payload, Principal principal, SimpMessageHeaderAccessor headerAccessor) {
        Principal authenticatedPrincipal = resolvePrincipal(principal, headerAccessor);
        if (authenticatedPrincipal == null) {
            throw new AccessDeniedException("Authentication required for websocket chat");
        }
        String sender = authenticatedPrincipal.getName();
        ChatMessageDto saved = chatService.persistMessage(sender, payload);
        if (saved != null && saved.getConversationId() != null) {
            gateway.sendToConversation(saved.getConversationId(), saved);
        }
    }

    private Principal resolvePrincipal(Principal principal, SimpMessageHeaderAccessor headerAccessor) {
        if (principal != null) {
            return principal;
        }
        Principal headerPrincipal = headerAccessor.getUser();
        if (headerPrincipal != null) {
            return headerPrincipal;
        }
        Map<String, Object> sessionAttributes = headerAccessor.getSessionAttributes();
        if (sessionAttributes == null) {
            return null;
        }
        Object sessionPrincipal = sessionAttributes.get("principal");
        if (sessionPrincipal instanceof Authentication authentication) {
            return authentication;
        }
        if (sessionPrincipal instanceof Principal sessionPrincipalValue) {
            return sessionPrincipalValue;
        }
        return null;
    }
}
