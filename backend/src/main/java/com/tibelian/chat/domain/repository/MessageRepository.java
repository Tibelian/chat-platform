package com.tibelian.chat.domain.repository;

import com.tibelian.chat.domain.model.MessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface MessageRepository extends JpaRepository<MessageEntity, UUID> {
    // Additional query methods can be added as needed, e.g. findByConversationId
}
