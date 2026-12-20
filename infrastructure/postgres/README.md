# Database users

The application never connects as the superuser or as the owner of the tables. Each part uses its own PostgreSQL user,
which can do only what that part needs. A bug or an injected query in the application therefore cannot read a table
directly, change data past the rules in procedures, or drop anything.

```mermaid
flowchart LR
  flyway["Flyway<br/>at start"] -->|"erp_owner"| schema[("Tables, views,<br/>procedures")]
  write["Pool erp-write<br/>changes"] -->|"erp_app: EXECUTE only"| procs[("Procedures")]
  read["Pool erp-read<br/>reads"] -->|"erp_reader: SELECT on views only"| views[("Views")]
  procs -->|"rights of erp_owner"| tables[("Tables")]
  views --> tables
```

## The three users

| User | May | Used by | Limits set on the user |
|---|---|---|---|
| `erp_owner` | owns the database and the schemas `app` and `audit`, creates and changes objects | Flyway when the application starts | none |
| `erp_app` | connect and `EXECUTE` the procedures it was granted; no table, no view | pool `erp-write` | statement 5 s, lock wait 2 s, idle transaction 10 s |
| `erp_reader` | connect and `SELECT` the views it was granted; no table, no procedure | pool `erp-read` | statement 10 s, idle transaction 10 s, every transaction read-only |

None of them is a superuser, and none can create roles or databases. The superuser `postgres` only runs
[`roles.sh`](roles.sh), which creates the database and these three users.

The limits are stored on the users (`alter role … set`), not in the application. A connection from any tool gets them
too, and a forgotten setting in code cannot remove them.

## How a change gets to a table

`erp_app` cannot write to a table, yet changes are saved. Every procedure is declared like this:

```sql
create or replace procedure app.account_block(p_id uuid, inout p_version bigint)
    language plpgsql
    security definer        -- runs with the rights of its owner, erp_owner
    set search_path = ''    -- every name must carry its schema
```

- **`security definer`** makes the procedure run with the rights of `erp_owner`. So `erp_app` can change data only
  in the way a procedure allows: with its checks, locks and versions. A plain `update app.accounts …` sent by
  `erp_app` is refused.
- **`set search_path = ''`** is required together with it. Without it, a procedure running with the owner's rights
  could pick up a function or table of the same name placed in another schema.
- **Nothing is open by default.** A migration removes `EXECUTE` for everyone from new routines
  (`alter default privileges … revoke execute … from public`). Each procedure file grants access itself, for example
  `grant execute on procedure app.account_block to erp_app`. Each view file does the same for `erp_reader`.

## Who made the change

Procedures do not take the person as a parameter. Before each write transaction the application sets
`erp.actor_id` for that transaction only (`set_config(…, true)`). Procedures and audit triggers read it through
`app.current_actor()`, which fails when it is missing. A write without a known person is therefore impossible.

## Database users are not application roles

The roles people have in the application, such as `administrator`, `sales` or `finance`, are rows in the table
`app.account_roles`. They decide which endpoints a person may call. All people work through the same two users,
`erp_app` and `erp_reader`. PostgreSQL users separate the parts of the system, not the people.

## Checked by tests

`DatabasePrivilegesIT` reads the PostgreSQL catalog, so a new table, view or procedure is covered without changing the
test. It fails when:

- `erp_app` can read or change any table or view;
- `erp_reader` can touch a table, or change a view;
- a procedure, or a function that `erp_app` may call, lacks `security definer`;
- a routine lacks an empty `search_path`;
- anyone (`public`) may execute a routine;
- one of the three users can do more than its role, for example create roles.

Each of these rules is also tested on a deliberately broken object, so a rule that never finds anything fails too.

## Changing the users

[`roles.sh`](roles.sh) runs each time `start.ps1` or `start.sh` starts the database. It creates what is missing and
sets passwords and limits again, so a changed password in `infrastructure/.env` takes effect at the next start. It
never deletes data.
