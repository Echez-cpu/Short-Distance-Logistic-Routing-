package com.example.vehicle_routing_problem;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@RestControllerAdvice
class ApiExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler
	ProblemDetail upstreamFailed(RestClientException e) {
		String reason = e instanceof RestClientResponseException response
				? "HTTP " + response.getStatusCode().value()
				: e.getClass().getSimpleName();
		// Nur die Ursache loggen: Die äußere Exception kann die Mapbox-URL samt Token enthalten.
		Throwable cause = NestedExceptionUtils.getRootCause(e);
		log.warn("Externer Dienst fehlgeschlagen: {}, Ursache: {}", reason, cause == null ? "-" : cause.toString());
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
				"Ein Routing- oder Geocoding-Dienst ist nicht erreichbar (" + reason + ").");
	}

}
