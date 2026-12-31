package com.example.vehicle_routing_problem.route;

import java.util.List;
import java.util.stream.IntStream;

import com.example.vehicle_routing_problem.AppProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
class VroomClient {

	private record Problem(List<Vehicle> vehicles, List<Job> jobs) {
	}

	private record Vehicle(int id, String profile, double[] start, double[] end,
			@JsonProperty("max_tasks") int maxTasks) {
	}

	private record Job(int id, double[] location) {
	}

	private record Solution(List<Route> routes) {
	}

	private record Route(List<Step> steps) {
	}

	private record Step(String type, Integer id) {
	}

	private final RestClient client;

	VroomClient(RestClient.Builder builder, AppProperties properties) {
		this.client = builder.baseUrl(properties.vroomUrl()).build();
	}

	/** Beste Reihenfolge für eine Rundtour ab und bis {@code depot}. */
	List<RouteRequest.Stop> optimize(RouteRequest.Stop depot, List<RouteRequest.Stop> stops) {
		return assign(depot, stops, 1).getFirst();
	}

	/**
	 * Verteilt die Stopps auf höchstens {@code vehicles} Rundtouren in bester Reihenfolge.
	 *
	 * <p>Ohne Obergrenze würde VROOM meist alles einem Fahrzeug geben, weil es die gesamte Fahrzeit minimiert.
	 */
	List<List<RouteRequest.Stop>> assign(RouteRequest.Stop depot, List<RouteRequest.Stop> stops, int vehicles) {
		double[] start = location(depot);
		int[] maxTasks = tasksPerVehicle(stops.size(), vehicles);
		Problem problem = new Problem(
				IntStream.range(0, maxTasks.length)
						.mapToObj(i -> new Vehicle(i + 1, "car", start, start, maxTasks[i]))
						.toList(),
				IntStream.range(0, stops.size()).mapToObj(i -> new Job(i, location(stops.get(i)))).toList());

		Solution solution = client.post()
				.uri("/")
				.contentType(MediaType.APPLICATION_JSON)
				.body(problem)
				.retrieve()
				.body(Solution.class);

		List<List<RouteRequest.Stop>> tours = solution == null || solution.routes() == null
				? List.of()
				: solution.routes().stream()
						.map(route -> route.steps().stream()
								.filter(step -> "job".equals(step.type()))
								.map(step -> stops.get(step.id()))
								.toList())
						.toList();
		if (tours.stream().mapToInt(List::size).sum() != stops.size()) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
					"Nicht alle Adressen sind auf der Straße erreichbar.");
		}
		return tours;
	}

	/** Gleichmäßig viele Stopps pro Fahrzeug; die Summe geht genau auf, damit alle Fahrzeuge fahren. */
	static int[] tasksPerVehicle(int stops, int vehicles) {
		int used = Math.min(stops, vehicles);
		return IntStream.range(0, used).map(i -> stops / used + (i < stops % used ? 1 : 0)).toArray();
	}

	private static double[] location(RouteRequest.Stop stop) {
		return new double[] { stop.lon(), stop.lat() };
	}

}
