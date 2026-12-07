package dev.temporalwork.processrest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public final class ProcessJournal {
    private static final Logger LOG = LoggerFactory.getLogger(ProcessJournal.class);
    private final JdbcTemplate jdbc;
    private final String address;
    private final String namespace;

    ProcessJournal(JdbcTemplate jdbc, String address, String namespace) {
        this.jdbc = jdbc;
        this.address = address;
        this.namespace = namespace;
    }

    public void signalAttempt(String workflowId, String signalName, boolean accepted) {
        try {
            jdbc.update("""
                    insert into process_signal_attempt(temporal_address, namespace, workflow_id, signal_name, accepted)
                    values (?, ?, ?, ?, ?)
                    """, address, namespace, workflowId, signalName, accepted);
        } catch (DataAccessException failure) {
            LOG.warn("Cannot save signal attempt for workflow {}", workflowId, failure);
        }
    }

    public void observation(String workflowId, String runId, String status, Instant observedAt) {
        try {
            jdbc.update("""
                    insert into process_workflow_observation(temporal_address, namespace, workflow_id, run_id, status, observed_at)
                    values (?, ?, ?, ?, ?, ?)
                    on conflict (temporal_address, namespace, workflow_id)
                    do update set run_id=excluded.run_id, status=excluded.status, observed_at=excluded.observed_at
                    where process_workflow_observation.observed_at <= excluded.observed_at
                    """, address, namespace, workflowId, runId, status, OffsetDateTime.ofInstant(observedAt, ZoneOffset.UTC));
        } catch (DataAccessException failure) {
            LOG.warn("Cannot save execution observation for workflow {}", workflowId, failure);
        }
    }
}
