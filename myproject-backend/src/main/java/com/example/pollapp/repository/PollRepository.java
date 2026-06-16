package com.example.pollapp.repository;

import com.example.pollapp.model.Poll;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PollRepository extends JpaRepository<Poll, Long> {

    Optional<Poll> findByTitle(String title);

    boolean existsByTitle(String title);
}