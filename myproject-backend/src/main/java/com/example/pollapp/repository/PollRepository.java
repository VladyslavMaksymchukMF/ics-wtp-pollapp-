package com.example.pollapp.repository;

import com.example.pollapp.model.Poll;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PollRepository extends JpaRepository<Poll, Long> {

    boolean existsByTitle(String title);

    List<Poll> findAllByCreator_UsernameOrderByDueDateDesc(String username);

    List<Poll> findAllByInvitedUsers_UsernameOrderByDueDateDesc(String username);

    List<Poll> findAllByIsPublicTrueOrderByDueDateDesc();

    long countByCreator_Username(String username);
}