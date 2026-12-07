package dev.temporalwork.pusher;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;

@RestControllerAdvice(assignableTypes = PusherController.class)
class SignalBodyLimit extends RequestBodyAdviceAdapter {
    private static final int MAX_BYTES = 2 * 1024 * 1024;

    @Override public boolean supports(MethodParameter parameter, Type type,
                                      Class<? extends HttpMessageConverter<?>> converter) {
        return type == PusherController.SignalRequest.class;
    }

    @Override public HttpInputMessage beforeBodyRead(HttpInputMessage input, MethodParameter parameter, Type type,
                                                    Class<? extends HttpMessageConverter<?>> converter) throws IOException {
        if (input.getHeaders().getContentLength() > MAX_BYTES) throw tooLarge();
        byte[] buffer = input.getBody().readNBytes(MAX_BYTES + 1);
        if (buffer.length > MAX_BYTES) throw tooLarge();
        return new HttpInputMessage() {
            @Override public InputStream getBody() { return new ByteArrayInputStream(buffer); }
            @Override public HttpHeaders getHeaders() { return input.getHeaders(); }
        };
    }

    private static ResponseStatusException tooLarge() {
        return new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Signal body is too large");
    }
}
