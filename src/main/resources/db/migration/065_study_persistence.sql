BEGIN;

-- Reuse the team's existing goal table. PostgreSQL rejects this change
-- if an account already has multiple goals of the same type.
ALTER TABLE public."StudyGoal"
    ADD CONSTRAINT study_goal_owner_type_unique UNIQUE (user_id, goal_type);

CREATE TABLE public.study_daily_target_history (
    user_id uuid NOT NULL REFERENCES public."UserAccount" (user_id),
    effective_date date NOT NULL,
    target_minutes integer CHECK (target_minutes > 0),
    PRIMARY KEY (user_id, effective_date)
);

CREATE TABLE public.study_daily_results (
    user_id uuid NOT NULL REFERENCES public."UserAccount" (user_id),
    study_date date NOT NULL,
    target_minutes integer NOT NULL CHECK (target_minutes > 0),
    completed_minutes integer NOT NULL CHECK (completed_minutes >= 0),
    PRIMARY KEY (user_id, study_date)
);

CREATE TABLE public.study_achievements (
    user_id uuid NOT NULL REFERENCES public."UserAccount" (user_id),
    milestone_days integer NOT NULL CHECK (milestone_days IN (3, 7, 30, 180, 365)),
    PRIMARY KEY (user_id, milestone_days)
);

-- Client access stays denied until the project configures an authenticated owner context.
ALTER TABLE public.study_daily_target_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.study_daily_results ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.study_achievements ENABLE ROW LEVEL SECURITY;

COMMIT;
