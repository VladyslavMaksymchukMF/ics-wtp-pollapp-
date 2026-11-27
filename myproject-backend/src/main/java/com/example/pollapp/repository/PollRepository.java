package com.example.pollapp.repository;

import com.example.pollapp.model.Poll;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface PollRepository extends JpaRepository<Poll, Long> {

    boolean existsByTitleAndCreator_Username(String title, String creatorUsername);

    // Auto-close: mark still-open polls whose due date has passed as finished. Returns the count.
    @Modifying
    @Query("UPDATE Poll p SET p.finished = true WHERE p.finished = false AND p.dueDate IS NOT NULL AND p.dueDate < :now")
    int closeExpired(@Param("now") Instant now);

    List<Poll> findAllByCreator_UsernameOrderByDueDateDesc(String username);

    // Server-side pagination + sorting for the Thymeleaf poll list (sort comes from the Pageable).
    // Fetch the creator in the same query so the list projection does not trigger a per-row select.
    @EntityGraph(attributePaths = "creator")
    Page<Poll> findByCreator_Username(String username, Pageable pageable);

    List<Poll> findAllByInvitedUsers_UsernameOrderByDueDateDesc(String username);

    // (public polls are fetched via findSelectablePublicPolls below)

    /**
     * Public polls the given user can pick from the dashboard: excludes their own polls and the
     * ones they were explicitly invited to (those show in other sections) at the DB level, so the
     * card builder does not have to walk each poll's invitedUsers collection (avoids an N+1).
     */
    @Query("SELECT p FROM Poll p WHERE p.isPublic = true " +
           "AND p.creator.username <> :user " +
           "AND :user NOT IN (SELECT iu.username FROM p.invitedUsers iu) " +
           "ORDER BY p.dueDate DESC")
    List<Poll> findSelectablePublicPolls(@Param("user") String user);

    long countByCreator_Username(String username);

    /**
     * Counts the creator's closed polls using the same definition the dashboard cards show: a poll
     * is closed when it is finished OR its due date has passed. Keeps the Open/Closed stat tiles
     * consistent with the per-card badges.
     */
    @Query("SELECT COUNT(p) FROM Poll p WHERE p.creator.username = :user " +
           "AND (p.finished = true OR (p.dueDate IS NOT NULL AND p.dueDate < :now))")
    long countClosedByCreator(@Param("user") String user, @Param("now") Instant now);

    /**
     * Counts the invites still actionable for the user — polls they were invited to that are not
     * past due and that they have not answered yet. Mirrors the filter in the "Invited to vote"
     * section so the dashboard tile does not have to materialize and map the whole list just to
     * read its size.
     */
    @Query("SELECT COUNT(p) FROM Poll p JOIN p.invitedUsers u WHERE u.username = :user " +
           "AND (p.dueDate IS NULL OR p.dueDate >= :now) " +
           "AND NOT EXISTS (SELECT 1 FROM Answer a " +
           "                WHERE a.question.poll = p AND a.respondent.username = :user)")
    long countPendingInvites(@Param("user") String user, @Param("now") Instant now);

    /**
     * Dashboard "My polls" with optional title search and a status filter, paginated. {@code status}
     * is one of all/open/closed/public; a blank {@code q} matches everything. Open/closed use the
     * same finished-OR-past-due definition as {@link #countClosedByCreator} and the card badges.
     */
    @EntityGraph(attributePaths = "creator")
    @Query("SELECT p FROM Poll p WHERE p.creator.username = :user " +
           "AND (:q = '' OR LOWER(p.title) LIKE LOWER(CONCAT('%', :q, '%'))) " +
           "AND (:status = 'all' " +
           "     OR (:status = 'open'   AND p.finished = false AND (p.dueDate IS NULL OR p.dueDate >= :now)) " +
           "     OR (:status = 'closed' AND (p.finished = true OR (p.dueDate IS NOT NULL AND p.dueDate < :now))) " +
           "     OR (:status = 'public' AND p.isPublic = true))")
    Page<Poll> searchByCreator(@Param("user") String user, @Param("q") String q,
                               @Param("status") String status, @Param("now") Instant now, Pageable pageable);
}