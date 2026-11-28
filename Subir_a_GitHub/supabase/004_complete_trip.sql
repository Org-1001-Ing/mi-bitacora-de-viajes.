begin;
alter table public.community_trips add column if not exists completed boolean not null default false;
grant insert(completed), update(completed) on public.community_trips to authenticated;
alter policy completed_trip_read on public.community_trips using (
    end_date < (statement_timestamp() at time zone 'America/Mexico_City')::date
    or (completed and end_date = (statement_timestamp() at time zone 'America/Mexico_City')::date)
);
alter policy completed_trip_insert on public.community_trips with check (
    author_id = (select auth.uid())
    and not coalesce((select auth.jwt()->>'is_anonymous')::boolean, false)
    and (end_date < (statement_timestamp() at time zone 'America/Mexico_City')::date
        or (completed and end_date = (statement_timestamp() at time zone 'America/Mexico_City')::date))
);
alter policy completed_trip_update on public.community_trips with check (
    author_id = (select auth.uid())
    and (end_date < (statement_timestamp() at time zone 'America/Mexico_City')::date
        or (completed and end_date = (statement_timestamp() at time zone 'America/Mexico_City')::date))
);
commit;
