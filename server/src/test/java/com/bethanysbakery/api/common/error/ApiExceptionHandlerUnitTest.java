package com.bethanysbakery.api.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.bethanysbakery.api.auth.AuthException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.core.MethodParameter;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class ApiExceptionHandlerUnitTest {

    private static final Environment NO_PROFILE_ENV = new org.springframework.mock.env.MockEnvironment();
    private static final Environment PROD_ENV = prodEnvironment();

    private static Environment prodEnvironment() {
        org.springframework.mock.env.MockEnvironment env = new org.springframework.mock.env.MockEnvironment();
        env.addActiveProfile("prod");
        return env;
    }

    private static HttpServletRequest request(String uri) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRequestURI(uri);
        return req;
    }

    @Test
    void validationErrorReturnsProblemWithFieldErrors() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        BeanPropertyBindingResult result = new BeanPropertyBindingResult("target", "target");
        result.addError(new FieldError("target", "name", "may not be blank"));
        MethodParameter param = mock(MethodParameter.class);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(param, result);

        ResponseEntity<Problem> response = handler.handleValidation(ex, request("/api/v1/orders"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isNull();
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.errors()).hasSize(1);
        assertThat(body.errors().get(0).field()).isEqualTo("name");
    }

    @Test
    void constraintViolationReturnsProblem() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        ConstraintViolation<Object> v = mock(ConstraintViolation.class);
        jakarta.validation.Path path = mock(jakarta.validation.Path.class);
        when(v.getPropertyPath()).thenReturn(path);
        when(path.toString()).thenReturn("name");
        when(v.getMessage()).thenReturn("size must be between 1 and 50");
        jakarta.validation.ConstraintViolationException ex =
            new jakarta.validation.ConstraintViolationException("boom", Set.of(v));

        ResponseEntity<Problem> response = handler.handleConstraintViolation(ex, request("/api/v1/orders"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.errors()).hasSize(1);
        assertThat(body.errors().get(0).message()).contains("size");
    }

    @Test
    void requestValidationReturnsProblemWithErrors() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        RequestValidationException ex = new RequestValidationException("phone", "must be E.164");

        ResponseEntity<Problem> response = handler.handleRequestValidation(ex, request("/api/v1/auth/otp/request"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.errors()).hasSize(1);
        assertThat(body.errors().get(0).field()).isEqualTo("phone");
    }

    @Test
    void publishValidationReturnsConflict() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        PublishValidationException ex = new PublishValidationException(
            java.util.List.of(new Problem.FieldError("menu", "no dates")));

        ResponseEntity<Problem> response = handler.handlePublishValidation(ex, request("/admin/v1/menus/1/publish"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("PUBLISH_VALIDATION_FAILED");
        assertThat(body.errors().get(0).field()).isEqualTo("menu");
    }

    @Test
    void oversizedUploadReturns413() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        MaxUploadSizeExceededException ex = new MaxUploadSizeExceededException(10_000_000L);

        ResponseEntity<Problem> response = handler.handleUploadTooLarge(ex, request("/api/v1/media"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("PAYLOAD_TOO_LARGE");
    }

    @Test
    void multipartErrorReturns400() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        MultipartException ex = new MultipartException("boundary missing");

        ResponseEntity<Problem> response = handler.handleMalformedMultipart(ex, request("/api/v1/media"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void missingServletPartReturnsFieldError() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        MissingServletRequestPartException ex = new MissingServletRequestPartException("photo");

        ResponseEntity<Problem> response = handler.handleMissingPart(ex, request("/api/v1/media"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.errors().get(0).field()).isEqualTo("photo");
    }

    @Test
    void unreadableBodyReturns400() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        org.springframework.http.converter.HttpMessageNotReadableException ex =
            new org.springframework.http.converter.HttpMessageNotReadableException("bad json");

        ResponseEntity<Problem> response = handler.handleUnreadable(ex, request("/api/v1/orders"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    void typeMismatchReturnsFieldError() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        MethodArgumentTypeMismatchException ex = new MethodArgumentTypeMismatchException(
            "not-a-uuid", java.util.UUID.class, "id", null, null);

        ResponseEntity<Problem> response = handler.handleTypeMismatch(ex, request("/api/v1/orders/1"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.errors().get(0).field()).isEqualTo("id");
    }

    @Test
    void notFoundReturnsProblem() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        NoResourceFoundException ex = new NoResourceFoundException(null, "/nope");

        ResponseEntity<Problem> response = handler.handleNotFound(ex, request("/nope"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("NOT_FOUND");
    }

    @Test
    void methodNotAllowedReturns405() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        HttpRequestMethodNotSupportedException ex = new HttpRequestMethodNotSupportedException("DELETE");

        ResponseEntity<Problem> response = handler.handleMethodNotAllowed(ex, request("/api/v1/orders"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("METHOD_NOT_ALLOWED");
    }

    @Test
    void unsupportedMediaTypeReturns415() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        HttpMediaTypeNotSupportedException ex = new HttpMediaTypeNotSupportedException(
            MediaType.TEXT_PLAIN, java.util.List.of(MediaType.APPLICATION_JSON));

        ResponseEntity<Problem> response = handler.handleUnsupportedMediaType(ex, request("/api/v1/orders"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("UNSUPPORTED_MEDIA_TYPE");
    }

    @Test
    void authExceptionReturnsStatusCodeAndCode() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        AuthException ex = AuthException.badRequest("OTP_INVALID", "wrong code");

        ResponseEntity<Problem> response = handler.handleAuth(ex, request("/api/v1/auth/otp/verify"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("OTP_INVALID");
    }

    @Test
    void authExceptionWithRetryAfterSetsHeader() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        AuthException ex = AuthException.rateLimited(60L);

        ResponseEntity<Problem> response = handler.handleAuth(ex, request("/api/v1/auth/otp/request"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("60");
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("RATE_LIMITED");
    }

    @Test
    void responseStatusExceptionMapsToRateLimited() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        ResponseStatusException ex = new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);

        ResponseEntity<Problem> response = handler.handleResponseStatus(ex, request("/api/v1/auth/otp/request"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("RATE_LIMITED");
    }

    @Test
    void responseStatusExceptionMapsNotFound() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        ResponseStatusException ex = new ResponseStatusException(HttpStatus.NOT_FOUND);

        ResponseEntity<Problem> response = handler.handleResponseStatus(ex, request("/api/v1/orders/1"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("NOT_FOUND");
    }

    @Test
    void unexpectedExceptionReturns500AndScrubsInProd() {
        ApiExceptionHandler handler = new ApiExceptionHandler(PROD_ENV);
        RuntimeException ex = new RuntimeException("buyer@example.com leaked");

        ResponseEntity<Problem> response = handler.handleUnexpected(ex, request("/api/v1/orders"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Problem body = response.getBody();
        assertThat(body.code()).isEqualTo("INTERNAL_ERROR");
        assertThat(body.detail()).isEqualTo("An unexpected error occurred");
    }

    @Test
    void publicReadPathsGetNoStoreCacheControl() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        NoResourceFoundException ex = new NoResourceFoundException(null, "/api/v1/menu-dates/1");

        ResponseEntity<Problem> response = handler.handleNotFound(ex, request("/api/v1/menu-dates/1"));

        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL))
            .isEqualTo("private, no-store, max-age=0");
    }

    @Test
    void nonPublicPathsDoNotGetNoStore() {
        ApiExceptionHandler handler = new ApiExceptionHandler(NO_PROFILE_ENV);
        NoResourceFoundException ex = new NoResourceFoundException(null, "/admin/v1/menus/1");

        ResponseEntity<Problem> response = handler.handleNotFound(ex, request("/admin/v1/menus/1"));

        assertThat(response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isNull();
    }
}
