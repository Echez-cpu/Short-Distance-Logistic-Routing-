package com.example.vehicle_routing_problem.route;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class GermanInstructionsTests {

	@ParameterizedTest
	@CsvSource(textBlock = """
			depart,      straight,     , Domstraße, ,     Losfahren auf Domstraße
			turn,        slight left,  , Ring,      B 51, Leicht links abbiegen auf Ring (B 51)
			new name,    straight,     , Ring,      ,     Geradeaus weiterfahren auf Ring
			end of road, right,        , ,          ,     Rechts abbiegen
			roundabout,  right,       2, Goldgasse, ,     Im Kreisverkehr die 2. Ausfahrt nehmen auf Goldgasse
			continue,    uturn,        , Ring,      ,     Wenden auf Ring
			arrive,      left,         , Ring,      ,     Ziel erreicht (links)
			""")
	void describes(String type, String modifier, Integer exit, String name, String ref, String expected) {
		var maneuver = new OsrmClient.Maneuver(type, modifier, exit, new double[] { 6.9, 50.9 });
		assertThat(GermanInstructions.describe(new OsrmClient.Step(1, 1, 1, name, ref, maneuver, null))).isEqualTo(expected);
	}

}
