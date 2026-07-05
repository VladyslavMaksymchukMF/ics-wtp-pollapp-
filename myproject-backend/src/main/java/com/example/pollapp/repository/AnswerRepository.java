package com.example.pollapp.repository;

import com.example.pollapp.model.Answer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AnswerRepository extends JpaRepository<Answer, Long> {

    @Query("SELECT a FROM Answer a JOIN FETCH a.respondent WHERE a.question.poll.id = :pollId ORDER BY a.respondent.username ASC")
    List<Answer> findAllByQuestion_Poll_Id(@Param("pollId") Long pollId);

    List<Answer> findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(Long pollId, String username);

    boolean existsByQuestion_Poll_IdAndRespondent_Username(Long pollId, String username);

    @Query("SELECT COUNT(DISTINCT a.question.poll.id) FROM Answer a WHERE a.respondent.username = :username")
    long countDistinctPollsByRespondentUsername(@Param("username") String username);

    @Query("SELECT DISTINCT a.question.poll.id FROM Answer a WHERE a.respondent.username = :username")
    List<Long> findDistinctPollIdsByRespondentUsername(@Param("username") String username);
}