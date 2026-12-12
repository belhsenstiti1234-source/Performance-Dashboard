-- Einmal im SQL Editor des bestehenden Performance Dashboard ausführen.
begin;
alter table public.daily_scores
  add column if not exists entry_form text,
  add column if not exists stable boolean,
  add column if not exists sync_rev uuid not null default gen_random_uuid();

create or replace function public.dashboard_new_revision() returns trigger
language plpgsql security invoker set search_path = '' as $$
begin
  new.sync_rev := gen_random_uuid();
  return new;
end $$;
revoke execute on function public.dashboard_new_revision() from public, anon, authenticated;
create or replace trigger dashboard_revision before insert or update on public.daily_scores
for each row execute function public.dashboard_new_revision();

-- Unveränderlicher Ausgangsbestand je Konto. Aktuelle Rekorde errechnet die App.
create table if not exists public.dashboard_origin (
  user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
  history text not null check(length(history) between 1 and 20000)
);
alter table public.dashboard_origin enable row level security;
revoke all on public.dashboard_origin from public, anon, authenticated;
grant select,insert on public.dashboard_origin to authenticated;
do $$
begin
  if not exists (select 1 from pg_policies where schemaname='public' and tablename='dashboard_origin' and policyname='own_origin') then
    create policy own_origin on public.dashboard_origin for all to authenticated
      using ((select auth.uid())=user_id) with check ((select auth.uid())=user_id);
  end if;
end $$;
notify pgrst, 'reload schema';
commit;
