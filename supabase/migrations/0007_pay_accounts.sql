-- MessWise 0007 (Atif, 4 Dec 2026): Pay bill.
--
-- The Canteen Manager saves where members pay: a bank account (IBAN, also used for the Raast QR, and an
-- optional Raast ID, which is a mobile number), an Easypaisa number or a JazzCash number. Members see them on
-- the Pay screen, pay in their own bank or wallet app, then send the receipt as before; the manager confirms.
-- MessWise still never holds or moves money.
-- Safe to run more than once.

create table if not exists messwise.pay_accounts (
  id         uuid primary key default gen_random_uuid(),
  place_id   uuid not null references messwise.places(id),
  kind       text not null check (kind in ('bank','easypaisa','jazzcash')),
  title      text not null check (length(trim(title)) between 2 and 60),
  bank       text not null default '' check (length(bank) <= 40),
  iban       text check (iban is null or iban ~ '^PK[0-9]{2}[A-Z]{4}[0-9]{16}$'),
  number     text check (number is null or number ~ '^03[0-9]{9}$'),
  position   int not null default 0,
  created_by uuid not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  check ((kind = 'bank' and iban is not null) or (kind <> 'bank' and number is not null and iban is null))
);
create index if not exists pay_accounts_place_idx on messwise.pay_accounts(place_id, position);
alter table messwise.pay_accounts enable row level security;
revoke all on messwise.pay_accounts from public, anon, authenticated;

-- ISO 13616 check digits (mod 97 = 1), so a mistyped IBAN is caught before anyone sends money to it.
create or replace function messwise.iban_ok(p text) returns boolean language plpgsql immutable as $$
declare s text; r int := 0; c text; i int;
begin
  if p is null or p !~ '^PK[0-9]{2}[A-Z]{4}[0-9]{16}$' then return false; end if;
  s := substr(p, 5) || substr(p, 1, 4);
  for i in 1 .. length(s) loop
    c := substr(s, i, 1);
    if c ~ '[A-Z]' then
      r := (r * 100 + (ascii(c) - 55)) % 97;
    else
      r := (r * 10 + c::int) % 97;
    end if;
  end loop;
  return r = 1;
end $$;

create or replace function messwise.pay_account_json(a messwise.pay_accounts) returns jsonb language sql stable as $$
  select jsonb_build_object('id', a.id, 'kind', a.kind, 'title', a.title, 'bank', a.bank, 'iban', a.iban, 'number', a.number,
                            'position', a.position, 'updated_at', a.updated_at)
$$;

-- Every member of the place can see where to pay; only Canteen Managers can change it.
create or replace function public.mw_pay_accounts(p_place uuid) returns jsonb language plpgsql stable security definer
set search_path = messwise, extensions, pg_temp as $$
declare me messwise.members := messwise.me_in(p_place);
begin
  return jsonb_build_object(
    'items', coalesce((select jsonb_agg(messwise.pay_account_json(a) order by a.position, a.created_at)
                         from messwise.pay_accounts a where a.place_id = p_place), '[]'::jsonb),
    'can_edit', messwise.is_manager(me));
end $$;

-- p: {place_id, id?, kind, title, bank?, iban?, number?}
create or replace function public.mw_pay_account_save(p jsonb) returns jsonb language plpgsql security definer
set search_path = messwise, extensions, pg_temp as $$
declare
  pl uuid := (p ->> 'place_id')::uuid;
  me messwise.members := messwise.require_manager(pl);
  aid uuid := nullif(p ->> 'id', '')::uuid;
  k text := coalesce(p ->> 'kind', '');
  t text := trim(coalesce(p ->> 'title', ''));
  bk text := left(trim(coalesce(p ->> 'bank', '')), 40);
  ib text := nullif(upper(regexp_replace(coalesce(p ->> 'iban', ''), '[^A-Za-z0-9]', '', 'g')), '');
  nb text := nullif(regexp_replace(coalesce(p ->> 'number', ''), '[^0-9]', '', 'g'), '');
  a messwise.pay_accounts;
begin
  if k not in ('bank','easypaisa','jazzcash') then perform messwise.err('INVALID', 'choose bank, Easypaisa or JazzCash'); end if;
  if length(t) not between 2 and 60 then perform messwise.err('INVALID', 'enter the account holder''s name'); end if;
  -- +92 3xx… or 92 3xx… becomes 03xx…
  if nb ~ '^923[0-9]{9}$' then nb := '0' || substr(nb, 3); end if;
  if nb is not null and nb !~ '^03[0-9]{9}$' then perform messwise.err('INVALID', 'mobile number must look like 03001234567'); end if;
  if k = 'bank' then
    if ib is null then perform messwise.err('INVALID', 'enter the IBAN'); end if;
    if not messwise.iban_ok(ib) then perform messwise.err('INVALID', 'this IBAN is not valid; check it on your bank app'); end if;
  else
    if nb is null then perform messwise.err('INVALID', 'enter the account number (mobile number)'); end if;
    ib := null; bk := '';
  end if;
  if aid is null then
    if (select count(*) from messwise.pay_accounts where place_id = pl) >= 4 then perform messwise.err('LIMIT', 'up to 4 accounts'); end if;
    insert into messwise.pay_accounts(place_id, kind, title, bank, iban, number, position, created_by)
    values (pl, k, t, bk, ib, nb, coalesce((select max(position) + 1 from messwise.pay_accounts where place_id = pl), 0), me.user_id)
    returning * into a;
    perform messwise.log(pl, 'pay_account_added', 'pay_account', a.id, 'Where to pay: ' || k || ' ' || t);
  else
    update messwise.pay_accounts set kind = k, title = t, bank = bk, iban = ib, number = nb, updated_at = now()
     where id = aid and place_id = pl returning * into a;
    if not found then perform messwise.err('NOT_FOUND', 'account not found'); end if;
    perform messwise.log(pl, 'pay_account_edited', 'pay_account', a.id, 'Where to pay changed: ' || k || ' ' || t);
  end if;
  return public.mw_pay_accounts(pl);
end $$;

create or replace function public.mw_pay_account_remove(p_id uuid) returns jsonb language plpgsql security definer
set search_path = messwise, extensions, pg_temp as $$
declare a messwise.pay_accounts; me messwise.members;
begin
  select * into a from messwise.pay_accounts where id = p_id;
  if not found then perform messwise.err('NOT_FOUND', 'account not found'); end if;
  me := messwise.require_manager(a.place_id);
  delete from messwise.pay_accounts where id = p_id;
  perform messwise.log(a.place_id, 'pay_account_removed', 'pay_account', a.id, 'Where to pay removed: ' || a.kind || ' ' || a.title);
  return public.mw_pay_accounts(a.place_id);
end $$;

-- ---------------------------------------------------------------- who can call what (as in 0004)
revoke all on all tables in schema messwise from public, anon, authenticated;
revoke execute on all functions in schema messwise from public;

do $$
declare f record;
begin
  -- Internal helpers keep a fixed search path (also covers the helpers added in 0005 and 0006).
  for f in
    select p.oid::regprocedure as sig from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'messwise' and p.prokind = 'f' and p.proconfig is null
  loop
    execute format('alter function %s set search_path = messwise, extensions, pg_temp', f.sig);
  end loop;
  -- Public API: signed-in users only, except the app settings read before sign-in.
  for f in
    select p.oid::regprocedure as sig from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public' and p.proname like 'mw\_%'
  loop
    execute format('revoke execute on function %s from public', f.sig);
    execute format('revoke execute on function %s from anon', f.sig);
    execute format('grant execute on function %s to authenticated', f.sig);
  end loop;
end $$;
grant execute on function public.mw_app_config() to anon;
grant execute on function messwise.can_upload(text) to authenticated;
grant execute on function messwise.can_view(text) to authenticated;
