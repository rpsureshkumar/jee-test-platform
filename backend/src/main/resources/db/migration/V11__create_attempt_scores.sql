-- Scores written when an attempt is submitted. Re-scoring replaces the rows of one attempt.
-- outcome is how the response was judged; marks follow the section's stored marking scheme.
create table attempt_question_scores (
    attempt_id  bigint        not null,
    question_id bigint        not null,
    section_id  bigint        not null,
    subject     varchar(20)   not null,
    outcome     varchar(20)   not null,
    marks       numeric(7, 2) not null,
    created_at  timestamp with time zone not null default now(),
    updated_at  timestamp with time zone not null default now(),
    constraint pk_attempt_question_scores primary key (attempt_id, question_id),
    constraint fk_attempt_question_scores_attempt_id foreign key (attempt_id) references attempts (id) on delete cascade,
    constraint fk_attempt_question_scores_question_id foreign key (question_id) references questions (id),
    constraint fk_attempt_question_scores_section_id foreign key (section_id) references test_sections (id),
    constraint ck_attempt_question_scores_outcome check (outcome in ('CORRECT', 'WRONG', 'PARTIAL', 'UNATTEMPTED'))
);

create index ix_attempt_question_scores_question_id on attempt_question_scores (question_id);
create index ix_attempt_question_scores_section_id on attempt_question_scores (section_id);

create table attempt_section_scores (
    attempt_id bigint        not null,
    section_id bigint        not null,
    subject    varchar(20)   not null,
    marks      numeric(7, 2) not null,
    created_at timestamp with time zone not null default now(),
    updated_at timestamp with time zone not null default now(),
    constraint pk_attempt_section_scores primary key (attempt_id, section_id),
    constraint fk_attempt_section_scores_attempt_id foreign key (attempt_id) references attempts (id) on delete cascade,
    constraint fk_attempt_section_scores_section_id foreign key (section_id) references test_sections (id)
);

create index ix_attempt_section_scores_section_id on attempt_section_scores (section_id);

create table attempt_subject_scores (
    attempt_id bigint        not null,
    subject    varchar(20)   not null,
    marks      numeric(7, 2) not null,
    created_at timestamp with time zone not null default now(),
    updated_at timestamp with time zone not null default now(),
    constraint pk_attempt_subject_scores primary key (attempt_id, subject),
    constraint fk_attempt_subject_scores_attempt_id foreign key (attempt_id) references attempts (id) on delete cascade,
    constraint ck_attempt_subject_scores_subject check (subject in ('Physics', 'Chemistry', 'Mathematics'))
);
