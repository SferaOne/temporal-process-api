package dev.temporalwork.processrest;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import io.temporal.api.workflowservice.v1.GetSystemInfoRequest;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.serviceclient.WorkflowServiceStubs;
import io.temporal.serviceclient.WorkflowServiceStubsOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.concurrent.TimeUnit;

@Configuration(proxyBeanMethods = false)
public class ProcessApiConfiguration {
    @Bean(destroyMethod = "shutdownNow")
    WorkflowServiceStubs temporalService(@Value("${process.temporal.address}") String address) {
        return WorkflowServiceStubs.newServiceStubs(
                WorkflowServiceStubsOptions.newBuilder().setTarget(address).build());
    }

    @Bean WorkflowClient temporalClient(WorkflowServiceStubs service,
                                        @Value("${process.temporal.namespace}") String namespace) {
        return WorkflowClient.newInstance(service,
                WorkflowClientOptions.newBuilder().setNamespace(namespace).build());
    }

    @Bean HealthIndicator temporalHealthIndicator(WorkflowServiceStubs service) {
        return () -> {
            try {
                service.blockingStub().withDeadlineAfter(2, TimeUnit.SECONDS)
                        .getSystemInfo(GetSystemInfoRequest.getDefaultInstance());
                return Health.up().build();
            } catch (RuntimeException error) {
                return Health.down().build();
            }
        };
    }

    @Bean ProcessJournal processJournal(JdbcTemplate jdbc, @Value("${process.temporal.address}") String address,
                                       @Value("${process.temporal.namespace}") String namespace) {
        return new ProcessJournal(jdbc, address, namespace);
    }

    @Bean Jackson2ObjectMapperBuilderCustomizer processJson() {
        return builder -> builder.featuresToEnable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .postConfigurer(mapper -> mapper.coercionConfigFor(LogicalType.Textual)
                        .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                        .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
    }
}
