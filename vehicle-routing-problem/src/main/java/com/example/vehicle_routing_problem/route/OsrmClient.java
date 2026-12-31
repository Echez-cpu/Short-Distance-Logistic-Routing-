package com.example.vehicle_routing_problem.route;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import com.example.vehicle_routing_problem.AppProperties;

import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class OsrmClient {

	record Response(List<Route> routes, List<Waypoint> waypoints) {
	}

	/** {@code distance}: Meter zwischen der angefragten Koordinate und der nächsten Straße. */
	record Waypoint(double distance) {
	}

	record Route(double distance, double duration, Geometry geometry, List<Leg> legs) {
	}

	record Geometry(String type, List<double[]> coordinates) {
	}

	record Leg(double distance, double duration, List<Step> steps, Annotation annotation) {
	}

	/** Werte je Straßensegment ohne Abbiegekosten; {@code Step} enthält sie dagegen. */
	record Annotation(double[] duration, double[] weight) {
	}

	record Step(double distance, double duration, double weight, String name, String ref, Maneuver maneuver,
			Geometry geometry) {
	}

	record Maneuver(String type, String modifier, Integer exit, double[] location) {
	}

	private final RestClient client;

	private final String baseUrl;

	OsrmClient(RestClient.Builder builder, AppProperties properties) {
		// OSRM antwortet auf "deflate" ohne zlib-Header, was Java nicht dekomprimieren kann.
		this.client = builder.defaultHeader(HttpHeaders.ACCEPT_ENCODING, "identity").build();
		this.baseUrl = properties.osrmUrl();
	}

	Response route(List<RouteRequest.Stop> stops) {
		String coordinates = stops.stream()
				.map(stop -> String.format(Locale.ROOT, "%.6f,%.6f", stop.lon(), stop.lat()))
				.collect(Collectors.joining(";"));
		return client.get()
				.uri(URI.create(baseUrl + "/route/v1/car/" + coordinates
						+ "?steps=true&overview=full&geometries=geojson&annotations=duration,weight"))
				.retrieve()
				.body(Response.class);
	}

}
