package com.example.hellospring.content;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ContentRepository extends JpaRepository<Content, Long> {
    @Query("select c.cacheRevision from Content c where c.id = :id")
    Optional<String> findCacheRevision(@Param("id") long id);
}
