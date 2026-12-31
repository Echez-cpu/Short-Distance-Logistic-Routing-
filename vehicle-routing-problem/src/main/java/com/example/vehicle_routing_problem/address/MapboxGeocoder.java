package com.example.vehicle_routing_problem.address;

import java.util.List;
import java.util.Optional;

import com.example.vehicle_routing_problem.AppProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Mapbox Geocoding v6. Nutzt temporäres Geocoding: Die Ergebnisse dürfen laut Mapbox nicht
 * gespeichert werden. Wer sie in die Datenbank schreibt, muss {@code permanent=true} setzen (kostenpflichtig).
 */
@Component
class MapboxGeocoder {

	record Match(String address, double lon, double lat, String confidence) {
	}

	private record Query(String q, String country, String language, String types, int limit, boolean autocomplete) {
	}

	private record BatchResponse(List<FeatureCollection> batch) {
	}

	private record FeatureCollection(List<Feature> features) {
	}

	private record Feature(Properties properties) {
	}

	private record Properties(
			@JsonProperty("full_address") String fullAddress,
			Coordinates coordinates,
			@JsonProperty("match_code") MatchCode matchCode) {
	}

	private record Coordinates(double longitude, double latitude) {
	}

	private record MatchCode(String confidence) {
	}

	private final RestClient client;

	private final String token;

	MapboxGeocoder(RestClient.Builder builder, AppProperties properties) {
		this.client = builder.baseUrl(properties.mapboxUrl()).build();
		this.token = properties.mapboxGeocodingToken();
	}

	/** Liefert pro Adresse genau einen Eintrag in gleicher Reihenfolge, leer bei keinem Treffer. */
	List<Optional<Match>> geocode(List<String> addresses) {
		if (token.isBlank()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"Kein Mapbox-Token gesetzt. MAPBOX_TOKEN in .env eintragen und die Container neu starten.");
		}
		List<Query> queries = addresses.stream()
				.map(address -> new Query(address, "de", "de", "address", 1, false))
				.toList();
		BatchResponse response;
		try {
			response = client.post()
					.uri("/search/geocode/v6/batch?access_token={token}", token)
					.contentType(MediaType.APPLICATION_JSON)
					.body(queries)
					.retrieve()
					.body(BatchResponse.class);
		}
		catch (RestClientResponseException e) {
			int status = e.getStatusCode().value();
			if (status == 401 || status == 403) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
						"Mapbox lehnt den Geocoding-Token ab (HTTP " + status + "). "
								+ "Ist er gültig und ohne URL-Beschränkung?");
			}
			throw e;
		}
		if (response == null || response.batch() == null || response.batch().size() != addresses.size()) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unerwartete Antwort vom Mapbox-Geocoding.");
		}
		return response.batch().stream().map(MapboxGeocoder::firstMatch).toList();
	}

	private static Optional<Match> firstMatch(FeatureCollection collection) {
		if (collection.features() == null || collection.features().isEmpty()) {
			return Optional.empty();
		}
		Properties properties = collection.features().getFirst().properties();
		return Optional.of(new Match(
				properties.fullAddress(),
				properties.coordinates().longitude(),
				properties.coordinates().latitude(),
				properties.matchCode() == null ? null : properties.matchCode().confidence()));
	}

}
