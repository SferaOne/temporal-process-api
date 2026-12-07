create table process_signal_attempt (
    id bigint generated always as identity primary key,
    temporal_address text not null,
    namespace text not null,
    workflow_id text not null,
    signal_name text not null,
    accepted boolean not null,
    attempted_at timestamptz not null default now()
);

create index process_signal_attempt_workflow_idx
    on process_signal_attempt (temporal_address, namespace, workflow_id, attempted_at desc);

create table process_workflow_observation (
    temporal_address text not null,
    namespace text not null,
    workflow_id text not null,
    run_id text not null,
    status text not null,
    observed_at timestamptz not null,
    primary key (temporal_address, namespace, workflow_id)
);
