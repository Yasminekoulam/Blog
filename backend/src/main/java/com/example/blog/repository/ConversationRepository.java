package com.example.blog.repository;

import com.example.blog.model.Conversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByParticipantAIdAndParticipantBId(Long participantAId, Long participantBId);

    Page<Conversation> findByParticipantAIdOrParticipantBId(Long participantAId, Long participantBId, Pageable pageable);
}
