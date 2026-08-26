package com.tibelian.chat.service;

import com.tibelian.chat.domain.model.ChatMessageDto;
import com.tibelian.chat.domain.model.MessageEntity;
import com.tibelian.chat.domain.repository.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class ChatService {

    private final MessageRepository messageRepository;

    public ChatService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    @Transactional
    public ChatMessageDto persistMessage(String sender, ChatMessageDto payload) {
        MessageEntity entity = new MessageEntity();
        entity.setConversationId(payload.getConversationId());
        entity.setSender(sender);
        entity.setContent(payload.getContent());
        entity.setCreatedAt(Instant.now());
        entity.setClientMessageId(payload.getClientMessageId());

        MessageEntity saved = messageRepository.save(entity);

        ChatMessageDto result = new ChatMessageDto();
        result.setId(saved.getId());
        result.setConversationId(saved.getConversationId());
        result.setSender(saved.getSender());
        result.setContent(saved.getContent());
        result.setTimestamp(saved.getCreatedAt());
        result.setClientMessageId(saved.getClientMessageId());
        return result;
    }
}
