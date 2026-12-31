package com.example.vehicle_routing_problem;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(
		String mapboxToken,
		String mapboxGeocodingToken,
		String mapboxUrl,
		String osrmUrl,
		String vroomUrl) {
}
