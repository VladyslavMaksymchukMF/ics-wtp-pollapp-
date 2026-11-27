-- Baseline schema for PollApp (MariaDB). Owned by Flyway; Hibernate ddl-auto is 'none'.
-- answer_type is VARCHAR (not ENUM) so adding new answer types never requires a schema change.

CREATE TABLE users (
    id       BIGINT       NOT NULL AUTO_INCREMENT,
    username VARCHAR(255) NOT NULL,
    email    VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    role     VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE polls (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    title       VARCHAR(255) NOT NULL,
    description TEXT         NULL,
    due_date    DATETIME(6)  NULL,
    finished    BIT(1)       NOT NULL,
    is_public   BIT(1)       NOT NULL,
    creator_id  BIGINT       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_poll_creator_title UNIQUE (creator_id, title),
    CONSTRAINT fk_polls_creator FOREIGN KEY (creator_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE questions (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    question_text VARCHAR(255) NOT NULL,
    answer_type   VARCHAR(32)  NOT NULL,
    poll_id       BIGINT       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_questions_poll FOREIGN KEY (poll_id) REFERENCES polls (id)
) ENGINE=InnoDB;

CREATE TABLE options (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    option_text VARCHAR(255) NOT NULL,
    question_id BIGINT       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_options_question FOREIGN KEY (question_id) REFERENCES questions (id)
) ENGINE=InnoDB;

CREATE TABLE answers (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    answer_value  VARCHAR(255) NOT NULL,
    question_id   BIGINT       NOT NULL,
    respondent_id BIGINT       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_answer_question_respondent UNIQUE (question_id, respondent_id),
    CONSTRAINT fk_answers_question FOREIGN KEY (question_id) REFERENCES questions (id),
    CONSTRAINT fk_answers_respondent FOREIGN KEY (respondent_id) REFERENCES users (id)
) ENGINE=InnoDB;

CREATE TABLE poll_invited_users (
    poll_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    PRIMARY KEY (poll_id, user_id),
    CONSTRAINT fk_invited_poll FOREIGN KEY (poll_id) REFERENCES polls (id),
    CONSTRAINT fk_invited_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB;
