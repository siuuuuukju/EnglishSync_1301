-- English Sync / Supabase SQL Editor에서 한 번 실행하세요.
-- 로컬 SQLite 회원과 온라인 익명 회원은 별개입니다.
-- 테이블 직접 쓰기는 금지하고, 로그인한 이용자에게 필요한 함수만 허용합니다.

create table if not exists public.englishsync_scores (
    attempt uuid primary key,
    player_id uuid not null references auth.users(id) on delete cascade,
    nickname text not null check (nickname ~ '^[A-Za-z0-9][*]{3}$'),
    school text not null check (length(school) between 1 and 120),
    school_level text not null check (school_level in ('중학교', '고등학교')),
    grade integer not null check (grade between 1 and 3),
    publisher text not null check (length(publisher) between 1 and 100),
    author text not null check (length(author) between 1 and 100),
    units text not null check (length(units) between 1 and 500),
    correct integer not null check (correct between 0 and 15),
    total integer not null check (total = 15),
    score integer generated always as (correct * 100 / total) stored,
    created_at timestamptz not null default now()
);

alter table public.englishsync_scores enable row level security;
revoke all on public.englishsync_scores from anon, authenticated;
grant select on public.englishsync_scores to authenticated;
drop policy if exists "Read own scores" on public.englishsync_scores;
create policy "Read own scores" on public.englishsync_scores
    for select to authenticated using ((select auth.uid()) = player_id);

create or replace function public.englishsync_submit(
    p_attempt uuid, p_nickname text, p_school text, p_level text, p_grade integer,
    p_publisher text, p_author text, p_units text, p_correct integer, p_total integer
) returns void
language plpgsql security definer set search_path = ''
as $$
begin
    if auth.uid() is null then
        raise exception 'Sign in first';
    end if;
    if exists (select 1 from public.englishsync_scores
               where attempt = p_attempt and player_id <> auth.uid()) then
        raise exception 'Attempt belongs to another user';
    end if;
    insert into public.englishsync_scores
        (attempt, player_id, nickname, school, school_level, grade,
         publisher, author, units, correct, total)
    values (p_attempt, auth.uid(), p_nickname, p_school, p_level, p_grade,
            p_publisher, p_author, p_units, p_correct, p_total)
    on conflict (attempt) do nothing; -- 통신 재시도에 따른 중복 점수 방지
end;
$$;

create or replace function public.englishsync_ranking(
    p_scope text, p_value text, p_level text, p_grade integer
) returns table (rank bigint, player_id uuid, nickname text, score integer)
language sql stable security definer set search_path = ''
as $$
    with attempts as (
        select s.*, row_number() over (
            partition by s.player_id
            order by s.score desc, s.created_at desc, s.attempt
        ) as pick
        from public.englishsync_scores s
        where auth.uid() is not null
          and s.school_level = p_level and s.grade = p_grade
          and ((p_scope = 'school' and s.school = p_value)
            or (p_scope = 'publisher' and s.publisher = p_value))
    ), ranked as (
        select rank() over (order by a.score desc) as rank,
               a.player_id, a.nickname, a.score
        from attempts a where a.pick = 1
    )
    select r.rank, r.player_id, r.nickname, r.score
    from ranked r
    where r.rank <= 50 or r.player_id = auth.uid()
    order by r.rank, r.player_id;
$$;

-- SECURITY DEFINER 함수는 기본 PUBLIC 실행 권한을 반드시 회수합니다.
revoke all on function public.englishsync_submit(uuid,text,text,text,integer,text,text,text,integer,integer) from public, anon;
revoke all on function public.englishsync_ranking(text,text,text,integer) from public, anon;
grant execute on function public.englishsync_submit(uuid,text,text,text,integer,text,text,text,integer,integer) to authenticated;
grant execute on function public.englishsync_ranking(text,text,text,integer) to authenticated;
