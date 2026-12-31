package com.example.vehicle_routing_problem.route;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TurnCostTests {

	@Test
	void separatesArtificialPenaltyFromTurnDuration() {
		// Zwei Segmente à 10 s; der erste Abschnitt endet mit einem Linksabbieger: 8 s real, 29 s künstlich.
		var costs = costs(step("depart", "straight", 18, 47), step("turn", "left", 13, 13),
				step("arrive", "right", 0, 0));

		assertThat(costs).containsExactly(
				new TurnCost(null, 0, 0, 0, false),
				new TurnCost("left", 8, 29, 0, false),
				new TurnCost(null, 3, 0, 0, false));
	}

	@Test
	void neverChargesRightTurnsForUnannouncedJunctions() {
		var costs = costs(step("depart", "straight", 14, 34), step("turn", "slight right", 10, 10),
				step("arrive", "right", 0, 0));

		assertThat(costs.get(1)).isEqualTo(new TurnCost("right", 4, 0, 20, false));
	}

	@Test
	void reportsRestrictedAccessSeparately() {
		var costs = costs(step("depart", "straight", 14, 10 + 3276.7), step("turn", "right", 10, 10),
				step("arrive", "right", 0, 0));

		assertThat(costs.get(1)).isEqualTo(new TurnCost("right", 4, 0, 0, true));
	}

	private static List<TurnCost> costs(OsrmClient.Step... steps) {
		var annotation = new OsrmClient.Annotation(new double[] { 10, 10 }, new double[] { 10, 10 });
		return TurnCost.of(new OsrmClient.Leg(0, 0, List.of(steps), annotation));
	}

	private static OsrmClient.Step step(String type, String modifier, double duration, double weight) {
		double[] point = { 6.5, 51.2 };
		return new OsrmClient.Step(0, duration, weight, "", "",
				new OsrmClient.Maneuver(type, modifier, null, point),
				new OsrmClient.Geometry("LineString", List.of(point, point)));
	}

}
