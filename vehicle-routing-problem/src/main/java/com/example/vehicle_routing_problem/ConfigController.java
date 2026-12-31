package com.example.vehicle_routing_problem;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Liefert den Karten-Token zur Laufzeit, damit er nicht im Frontend-Code steht. */
@RestController
class ConfigController {

	record ClientConfig(String mapboxToken) {
	}

	private final AppProperties properties;

	ConfigController(AppProperties properties) {
		this.properties = properties;
	}

	@GetMapping("/api/config")
	ClientConfig config() {
		String token = properties.mapboxToken();
		if (!token.isBlank() && !token.startsWith("pk.")) {
			throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
					"MAPBOX_TOKEN muss ein öffentlicher Token sein (beginnt mit pk.).");
		}
		return new ClientConfig(token);
	}

}
