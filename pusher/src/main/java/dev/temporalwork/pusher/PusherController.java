package dev.temporalwork.pusher;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.NullNode;
import dev.temporalwork.processrest.ProcessJournal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.temporal.client.WorkflowClient;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

@RestController
@RequestMapping("/proc/{workflow_id}")
class PusherController {
    private final WorkflowClient temporal;
    private final ProcessJournal journal;

    PusherController(WorkflowClient temporal, ProcessJournal journal) {
        this.temporal = temporal;
        this.journal = journal;
    }

    @Operation(summary = "Signal a Temporal workflow", tags = "Signals")
    @ApiResponse(responseCode = "200", description = "Signal accepted or Temporal error in the response")
    @ApiResponse(responseCode = "400", description = "Invalid JSON or missing signal_name")
    @ApiResponse(responseCode = "413", description = "Signal body exceeds 2 MiB")
    @PostMapping(value = "/push", consumes = "application/json")
    ResponseEntity<SignalResponse> push(@PathVariable("workflow_id") String workflowId, @RequestBody SignalRequest body) {
        String name = body.signalName();
        if (name == null || name.isBlank()) return invalid(workflowId);
        JsonNode payload = body.payload() == null ? NullNode.instance : body.payload();
        try {
            temporal.newUntypedWorkflowStub(workflowId).signal(name, payload);
        } catch (RuntimeException failure) {
            journal.signalAttempt(workflowId, name, false);
            return ResponseEntity.ok(new SignalResponse(workflowId, name, "error", failure.getMessage()));
        }
        journal.signalAttempt(workflowId, name, true);
        return ResponseEntity.ok(new SignalResponse(workflowId, name, "success", null));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<SignalResponse> malformed(HttpServletRequest request) {
        return invalid(workflowId(request));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<SignalResponse> status(ResponseStatusException failure, HttpServletRequest request) {
        return ResponseEntity.status(failure.getStatusCode()).body(
                new SignalResponse(workflowId(request), null, "error", failure.getReason()));
    }

    private static String workflowId(HttpServletRequest request) {
        var path = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return path instanceof Map<?, ?> variables ? (String) variables.get("workflow_id") : null;
    }

    private static ResponseEntity<SignalResponse> invalid(String workflowId) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new SignalResponse(workflowId, null, "error", "Expected JSON with signal_name"));
    }

    record SignalRequest(
            @JsonProperty("signal_name")
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "payment_received") String signalName,
            JsonNode payload) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record SignalResponse(@JsonProperty("workflow_id") String workflowId,
                          @JsonProperty("signal_name") String signalName, String status, String error) {}
}
