-- Coursework schema adapted from Roman's original DDL; do not run on the original database.
DO $guard$ BEGIN
 IF current_database() NOT IN ('deadlock_coursework','deadlock_coursework_test') THEN RAISE EXCEPTION 'Choose an isolated coursework database'; END IF;
END $guard$;

CREATE OR REPLACE FUNCTION public.get_inventory_at(
    p_participant_id bigint,
    p_second integer
)
RETURNS TABLE (item_name text, purchase_time_s integer)
LANGUAGE sql
STABLE
AS $$
    SELECT p.item_name, p.purchase_time_s
    FROM public.v_purchase_details AS p
    WHERE p.participant_id = p_participant_id
      AND p.purchase_time_s <= p_second
      AND (p.removed_time_s IS NULL OR p.removed_time_s > p_second);
$$;
