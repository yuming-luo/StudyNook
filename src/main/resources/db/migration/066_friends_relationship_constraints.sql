BEGIN;

-- An accepted request represents the friendship for both users.
-- The application maps a declined request to the existing REJECTED enum value.
ALTER TABLE public."FriendRequest"
    ALTER COLUMN sender_id SET NOT NULL,
    ALTER COLUMN receiver_id SET NOT NULL,
    ALTER COLUMN status SET NOT NULL,
    ADD CONSTRAINT friend_request_distinct_users CHECK (sender_id <> receiver_id);

-- This rejects a second row even when the sender and receiver are reversed.
-- Review any existing conflicting rows before applying this migration.
CREATE UNIQUE INDEX friend_request_unordered_pair
    ON public."FriendRequest" (LEAST(sender_id, receiver_id), GREATEST(sender_id, receiver_id));

COMMIT;
