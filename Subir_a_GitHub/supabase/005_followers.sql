begin;
create table if not exists public.community_follows (
 follower_id uuid not null references public.community_profiles(user_id) on delete cascade,
 following_id uuid not null references public.community_profiles(user_id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(follower_id,following_id),
 check(follower_id <> following_id)
);
create index if not exists community_follows_following_idx on public.community_follows(following_id,created_at desc,follower_id);
alter table public.community_follows enable row level security;
revoke all on public.community_follows from public,anon,authenticated;
grant select on public.community_follows to anon,authenticated;
grant insert(follower_id,following_id),delete on public.community_follows to authenticated;
create policy follows_read on public.community_follows for select to anon,authenticated using(true);
create policy follows_insert on public.community_follows for insert to authenticated with check(
 follower_id=(select auth.uid()) and not coalesce((select auth.jwt()->>'is_anonymous')::boolean,false)
);
create policy follows_delete on public.community_follows for delete to authenticated using(follower_id=(select auth.uid()));
create or replace function public.community_profile_stats(p_user uuid) returns jsonb
language sql stable security invoker set search_path=public as $$
 select jsonb_build_object(
  'posts',(select count(*) from public.community_trips where author_id=p_user),
  'followers',(select count(*) from public.community_follows where following_id=p_user),
  'following',(select count(*) from public.community_follows where follower_id=p_user),
  'is_following',exists(select 1 from public.community_follows where follower_id=(select auth.uid()) and following_id=p_user)
 );
$$;
revoke all on function public.community_profile_stats(uuid) from public;
grant execute on function public.community_profile_stats(uuid) to anon,authenticated;
notify pgrst,'reload schema';
commit;
