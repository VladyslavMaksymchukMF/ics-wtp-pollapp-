package com.example.pollapp.repository;

import com.example.pollapp.dto.PollCount;
import com.example.pollapp.model.Answer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface AnswerRepository extends JpaRepository<Answer, Long> {

    @Modifying
    @Query("DELETE FROM Answer a WHERE a.question.poll.id = :pollId")
    void deleteByPollId(@Param("pollId") Long pollId);

    @Modifying
    @Query("DELETE FROM Answer a WHERE a.question.id = :questionId")
    void deleteByQuestionId(@Param("questionId") Long questionId);

    @Modifying
    @Query("DELETE FROM Answer a WHERE a.respondent.id = :userId")
    void deleteByRespondentId(@Param("userId") Long userId);

    @Query("SELECT a FROM Answer a JOIN FETCH a.respondent WHERE a.question.poll.id = :pollId ORDER BY a.respondent.username ASC")
    List<Answer> findAllByQuestion_Poll_Id(@Param("pollId") Long pollId);

    List<Answer> findAllByQuestion_Poll_IdAndRespondent_UsernameOrderByQuestion_IdAsc(Long pollId, String username);

    boolean existsByQuestion_Poll_IdAndRespondent_Username(Long pollId, String username);

    boolean existsByQuestion_Poll_Id(Long pollId);

    @Query("SELECT COUNT(DISTINCT a.question.poll.id) FROM Answer a WHERE a.respondent.username = :username")
    long countDistinctPollsByRespondentUsername(@Param("username") String username);

    @Query("SELECT DISTINCT a.question.poll.id FROM Answer a WHERE a.respondent.username = :username")
    List<Long> findDistinctPollIdsByRespondentUsername(@Param("username") String username);

    // Distinct respondents per poll for a set of polls — one query backs the dashboard cards.
    @Query("SELECT a.question.poll.id AS pollId, COUNT(DISTINCT a.respondent.id) AS cnt " +
           "FROM Answer a WHERE a.question.poll.id IN :pollIds GROUP BY a.question.poll.id")
    List<PollCount> countRespondentsByPollIds(@Param("pollIds") Collection<Long> pollIds);
}