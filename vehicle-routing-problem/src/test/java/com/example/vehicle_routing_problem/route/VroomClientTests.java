package com.example.vehicle_routing_problem.route;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VroomClientTests {

	@Test
	void spreadsStopsEvenlyOverAllVehicles() {
		assertThat(VroomClient.tasksPerVehicle(14, 6)).containsExactly(3, 3, 2, 2, 2, 2);
		assertThat(VroomClient.tasksPerVehicle(12, 6)).containsExactly(2, 2, 2, 2, 2, 2);
		assertThat(VroomClient.tasksPerVehicle(7, 1)).containsExactly(7);
	}

	@Test
	void leavesOutVehiclesWithoutStops() {
		assertThat(VroomClient.tasksPerVehicle(2, 6)).containsExactly(1, 1);
	}

}
