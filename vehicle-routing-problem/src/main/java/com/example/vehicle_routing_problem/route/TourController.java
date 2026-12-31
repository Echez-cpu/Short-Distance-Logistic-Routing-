package com.example.vehicle_routing_problem.route;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Verteilt die Stopps auf mehrere Fahrzeuge, die alle am Depot starten und enden. */
@RestController
class TourController {

	private static final int MAX_VEHICLES = 20;

	/** Der erste Stopp ist das Depot. */
	record ToursRequest(List<RouteRequest.Stop> stops, int vehicles) {
	}

	/** {@code vehicle} zählt ab 1. */
	record Tour(int vehicle, double distance, double duration, List<Leg> legs) {
	}

	/** Teilstrecke zum Stopp {@code stopId}; {@code times} siehe {@link LegPath}. */
	record Leg(int stopId, double distance, double duration, List<double[]> coordinates, List<Double> times) {
	}

	private final OsrmClient osrm;

	private final VroomClient vroom;

	TourController(OsrmClient osrm, VroomClient vroom) {
		this.osrm = osrm;
		this.vroom = vroom;
	}

	@PostMapping("/api/tours")
	List<Tour> tours(@RequestBody ToursRequest request) {
		RouteController.requireValidSize(request.stops());
		if (request.vehicles() < 1 || request.vehicles() > MAX_VEHICLES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"Möglich sind 1 bis " + MAX_VEHICLES + " Fahrzeuge.");
		}
		RouteRequest.Stop depot = request.stops().getFirst();
		List<RouteRequest.Stop> deliveries = request.stops().subList(1, request.stops().size());
		RouteController.requireInsideMap(request.stops(), osrm.route(request.stops()));

		List<List<RouteRequest.Stop>> assigned = vroom.assign(depot, deliveries, request.vehicles());
		List<Tour> tours = new ArrayList<>();
		for (int i = 0; i < assigned.size(); i++) {
			tours.add(tour(i + 1, RouteController.roundTrip(depot, assigned.get(i))));
		}
		return tours;
	}

	private Tour tour(int vehicle, List<RouteRequest.Stop> stops) {
		OsrmClient.Route route = osrm.route(stops).routes().getFirst();
		List<Leg> legs = new ArrayList<>();
		for (int i = 0; i < route.legs().size(); i++) {
			OsrmClient.Leg leg = route.legs().get(i);
			LegPath path = LegPath.of(leg);
			legs.add(new Leg(stops.get(i + 1).id(), leg.distance(), leg.duration(), path.coordinates(),
					path.times()));
		}
		return new Tour(vehicle, route.distance(), route.duration(), legs);
	}

}
