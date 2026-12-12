create table public.daily_entries (
 owner_id uuid default auth.uid() references auth.users on delete cascade,
 day date not null,
 data jsonb not null check(jsonb_typeof(data)='object'),
 revision integer not null default 1,
 primary key(owner_id, day)
);
alter table public.daily_entries enable row level security;
revoke all on public.daily_entries from anon, authenticated;
grant select,insert,update on public.daily_entries to authenticated;
create policy own_days on public.daily_entries for all to authenticated
 using (owner_id = (select auth.uid())) with check (owner_id = (select auth.uid()));
alter publication supabase_realtime add table public.daily_entries;
