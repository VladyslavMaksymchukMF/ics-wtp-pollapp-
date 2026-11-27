package com.example.pollapp.repository;

import com.example.pollapp.dto.PollCount;
import com.example.pollapp.model.Question;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    // Question count per poll for a set of polls — one query backs the dashboard cards.
    @Query("SELECT q.poll.id AS pollId, COUNT(q.id) AS cnt " +
           "FROM Question q WHERE q.poll.id IN :pollIds GROUP BY q.poll.id")
    List<PollCount> countQuestionsByPollIds(@Param("pollIds") Collection<Long> pollIds);
}
