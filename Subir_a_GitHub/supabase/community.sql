begin;

create table public.community_profiles (
    user_id uuid primary key references auth.users(id) on delete cascade,
    username text not null unique check (username ~ '^[a-z0-9_]{3,24}$'),
    display_name text not null check (char_length(btrim(display_name)) between 1 and 80),
    bio text not null default '' check (char_length(bio) <= 250),
    avatar text not null default '' check (char_length(avatar) <= 100000)
);

create table public.community_trips (
    author_id uuid not null references public.community_profiles(user_id) on delete cascade,
    trip_id text not null check (trip_id ~ '^[A-Za-z0-9_-]{1,80}$'),
    title text not null check (char_length(btrim(title)) between 1 and 100),
    destination text not null check (char_length(btrim(destination)) between 1 and 100),
    end_date date not null check (end_date between date '1900-01-01' and date '2200-12-31'),
    story text not null default '' check (char_length(story) <= 1400),
    cover text not null default '' check (char_length(cover) <= 200000),
    published_at timestamptz not null default now(),
    primary key (author_id, trip_id)
);

create index community_trips_feed_idx
    on public.community_trips (published_at desc, author_id, trip_id);

alter table public.community_profiles enable row level security;
alter table public.community_trips enable row level security;

revoke all on public.community_profiles, public.community_trips from public, anon, authenticated;
grant select on public.community_profiles, public.community_trips to anon, authenticated;
grant insert (user_id, username, display_name, bio, avatar),
      update (user_id, username, display_name, bio, avatar)
    on public.community_profiles to authenticated;
grant insert (author_id, trip_id, title, destination, end_date, story, cover),
      update (author_id, trip_id, title, destination, end_date, story, cover), delete
    on public.community_trips to authenticated;

create policy public_profile_read on public.community_profiles
    for select to anon, authenticated using (true);
create policy profile_owner_insert on public.community_profiles
    for insert to authenticated with check (
        user_id = (select auth.uid()) and not coalesce((select auth.jwt() ->> 'is_anonymous')::boolean, false)
    );
create policy profile_owner_update on public.community_profiles
    for update to authenticated using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

create policy completed_trip_read on public.community_trips
    for select to anon, authenticated
    using (end_date < (statement_timestamp() at time zone 'America/Mexico_City')::date);
create policy completed_trip_insert on public.community_trips
    for insert to authenticated with check (
        author_id = (select auth.uid())
        and not coalesce((select auth.jwt() ->> 'is_anonymous')::boolean, false)
        and end_date < (statement_timestamp() at time zone 'America/Mexico_City')::date
    );
create policy completed_trip_update on public.community_trips
    for update to authenticated using (author_id = (select auth.uid()))
    with check (
        author_id = (select auth.uid())
        and end_date < (statement_timestamp() at time zone 'America/Mexico_City')::date
    );
create policy completed_trip_delete on public.community_trips
    for delete to authenticated using (author_id = (select auth.uid()));

commit;

