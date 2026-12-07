package dev.temporalwork.pooler;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.temporalwork.processrest.ProcessJournal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowFailedException;
import io.temporal.client.WorkflowStub;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@RestController
@RequestMapping(value = "/proc/{workflow_id}", produces = "application/json")
@ApiResponse(responseCode = "200", description = "Temporal execution or error details",
        content = @Content(schema = @Schema(implementation = PoolerController.ProcessResponse.class)))
class PoolerController {
    private final WorkflowClient temporal;
    private final ProcessJournal journal;

    PoolerController(WorkflowClient temporal, ProcessJournal journal) {
        this.temporal = temporal;
        this.journal = journal;
    }

    @Operation(summary = "Describe the workflow execution", tags = "Workflows")
    @GetMapping("/status")
    ObjectNode status(@PathVariable("workflow_id") String id) {
        return read(id, false, null);
    }

    @Operation(summary = "Query get_progress on the workflow", tags = "Workflows")
    @GetMapping("/progress")
    ObjectNode progress(@PathVariable("workflow_id") String id) {
        return read(id, true, null);
    }

    @Operation(summary = "Get the workflow result", tags = "Workflows")
    @ApiResponse(responseCode = "400", description = "Invalid wait value")
    @GetMapping("/result")
    ResponseEntity<ObjectNode> result(@PathVariable("workflow_id") String id,
            @Parameter(description = "Maximum wait in seconds. Omit for an immediate response while running", example = "5")
            @RequestParam(name = "wait", required = false) String wait) {
        int seconds;
        try {
            seconds = wait == null ? 0 : Integer.parseInt(wait);
            if (seconds < 0) throw new NumberFormatException();
        } catch (NumberFormatException failure) {
            return ResponseEntity.badRequest().body(response(id)
                    .put("error", "wait must be a non-negative integer in seconds"));
        }
        return ResponseEntity.ok(read(id, false, seconds));
    }

    private ObjectNode read(String id, boolean progress, Integer wait) {
        ObjectNode response = response(id);
        try {
            WorkflowStub workflow = temporal.newUntypedWorkflowStub(id);
            describe(id, workflow, response);
            if (progress) {
                response.set("progress", workflow.query("get_progress", JsonNode.class));
                response.put("found", true);
            }
            if (wait != null) result(id, workflow, response, wait);
            return response;
        } catch (RuntimeException failure) {
            ObjectNode error = response(id).put("error", failure.getMessage());
            if (progress) error.put("found", false);
            return error;
        }
    }

    private void result(String id, WorkflowStub workflow, ObjectNode response, int wait) {
        if (wait == 0 && "RUNNING".equals(response.path("status").asText())) return;
        try {
            JsonNode value = workflow.getResult(Math.max(1, wait), TimeUnit.SECONDS, JsonNode.class);
            describe(id, workflow, response);
            response.set("result", value);
        } catch (TimeoutException failure) {
            response.put("error", "Result not ready within " + wait + "s");
        } catch (WorkflowFailedException failure) {
            describe(id, workflow, response);
            Throwable cause = failure.getCause();
            response.put("error", cause == null ? failure.getMessage() : cause.getMessage());
        }
    }

    private void describe(String id, WorkflowStub workflow, ObjectNode response) {
        Instant observed = Instant.now();
        var description = workflow.describe();
        String runId = description.getExecution().getRunId();
        String status = description.getStatus().name().replace("WORKFLOW_EXECUTION_STATUS_", "");
        response.put("run_id", runId).put("status", status);
        response.put("start_time", description.getStartTime() == null ? null : description.getStartTime().toString());
        response.put("close_time", description.getCloseTime() == null ? null : description.getCloseTime().toString());
        journal.observation(id, runId, status, observed);
    }

    private static ObjectNode response(String id) { return JsonNodeFactory.instance.objectNode().put("workflow_id", id); }

    record ProcessResponse(@JsonProperty("workflow_id") String workflowId, @JsonProperty("run_id") String runId,
                           String status, @JsonProperty("start_time") String startTime,
                           @JsonProperty("close_time") String closeTime, Boolean found,
                           JsonNode progress, JsonNode result, String error) {}
}
