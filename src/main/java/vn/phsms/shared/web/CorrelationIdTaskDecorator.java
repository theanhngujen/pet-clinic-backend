package vn.phsms.shared.web;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.stereotype.Component;

/**
 * Keeps the correlation id of a request on the log lines of the work it starts on another thread, such as the listeners
 * of the domain events it publishes. Spring Boot applies it to the application's task executor.
 */
@Component
class CorrelationIdTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable task) {
        var correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId == null) {
            return task;
        }
        return () -> {
            MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
            try {
                task.run();
            } finally {
                MDC.remove(CorrelationIdFilter.MDC_KEY);
            }
        };
    }
}
