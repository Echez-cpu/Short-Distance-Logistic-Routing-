package com.example.vehicle_routing_problem.route;

import java.util.List;

/** Der erste Stopp ist das Depot: Die Tour startet und endet dort. */
record RouteRequest(List<Stop> stops, boolean optimize) {

	record Stop(int id, String name, double lon, double lat) {
	}

}
