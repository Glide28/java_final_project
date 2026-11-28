package com.example.hellospring.messages;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {
    List<Message> findTop30ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "author")
    List<Message> findTop30ByContentIsNotNullOrderByCreatedAtDesc();
}
