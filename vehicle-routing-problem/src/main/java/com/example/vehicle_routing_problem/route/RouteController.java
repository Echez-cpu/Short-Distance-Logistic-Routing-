package com.example.vehicle_routing_problem.route;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class RouteController {

	private static final int MAX_STOPS = 100;

	/** OSRM rastet beliebig weit entfernte Punkte auf der nächsten bekannten Straße ein. */
	private static final double MAX_SNAP_METERS = 1000;

	record RouteResponse(double distance, double duration, OsrmClient.Geometry geometry, List<Leg> legs) {
	}

	/** Teilstrecke zum Stopp {@code stopId}. */
	record Leg(int stopId, double distance, double duration, List<Step> steps) {
	}

	record Step(String instruction, double distance, double[] location, TurnCost turnCost) {
	}

	private final OsrmClient osrm;

	private final VroomClient vroom;

	RouteController(OsrmClient osrm, VroomClient vroom) {
		this.osrm = osrm;
		this.vroom = vroom;
	}

	@PostMapping("/api/route")
	RouteResponse route(@RequestBody RouteRequest request) {
		requireValidSize(request.stops());
		RouteRequest.Stop depot = request.stops().getFirst();
		List<RouteRequest.Stop> deliveries = request.stops().subList(1, request.stops().size());

		List<RouteRequest.Stop> tour = roundTrip(depot, deliveries);
		OsrmClient.Response response = osrm.route(tour);
		// Vor der Optimierung prüfen: VROOM bricht sonst ab, ohne den Stopp zu nennen.
		requireInsideMap(tour, response);
		if (request.optimize()) {
			tour = roundTrip(depot, vroom.optimize(depot, deliveries));
			response = osrm.route(tour);
		}

		OsrmClient.Route route = response.routes().getFirst();
		List<Leg> legs = new ArrayList<>();
		for (int i = 0; i < route.legs().size(); i++) {
			OsrmClient.Leg leg = route.legs().get(i);
			List<TurnCost> turnCosts = TurnCost.of(leg);
			List<Step> steps = new ArrayList<>();
			for (int j = 0; j < leg.steps().size(); j++) {
				OsrmClient.Step step = leg.steps().get(j);
				steps.add(new Step(GermanInstructions.describe(step), step.distance(),
						step.maneuver().location(), turnCosts.get(j)));
			}
			legs.add(new Leg(tour.get(i + 1).id(), leg.distance(), leg.duration(), steps));
		}
		return new RouteResponse(route.distance(), route.duration(), route.geometry(), legs);
	}

	static void requireValidSize(List<RouteRequest.Stop> stops) {
		if (stops == null || stops.size() < 2 || stops.size() > MAX_STOPS) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Eine Route braucht 2 bis " + MAX_STOPS + " Adressen.");
		}
	}

	static List<RouteRequest.Stop> roundTrip(RouteRequest.Stop depot, List<RouteRequest.Stop> deliveries) {
		List<RouteRequest.Stop> tour = new ArrayList<>();
		tour.add(depot);
		tour.addAll(deliveries);
		tour.add(depot);
		return tour;
	}

	static void requireInsideMap(List<RouteRequest.Stop> tour, OsrmClient.Response response) {
		for (int i = 0; i < tour.size(); i++) {
			if (response.waypoints().get(i).distance() > MAX_SNAP_METERS) {
				throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
						"„" + tour.get(i).name() + "“ liegt außerhalb des geladenen Kartengebiets (OSM_PBF_URL).");
			}
		}
	}

}
