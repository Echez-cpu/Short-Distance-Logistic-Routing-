package com.example.vehicle_routing_problem.address;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class AddressCsvParserTests {

	@Test
	void readsSemicolonFileWithSeparateColumns() {
		var rows = AddressCsvParser.parse(utf8("\uFEFFName;Straße;PLZ;Ort\nDepot;Domstr. 1;50668;Köln\n"));
		assertThat(rows).containsExactly(new AddressRow(2, "Depot", "Domstr. 1, 50668 Köln"));
	}

	@Test
	void readsQuotedAddressColumnAndFallsBackToAddressAsName() {
		var rows = AddressCsvParser.parse(utf8("adresse\n\"Domstr. 1, 50668 Köln\"\n"));
		assertThat(rows).containsExactly(new AddressRow(2, "Domstr. 1, 50668 Köln", "Domstr. 1, 50668 Köln"));
	}

	@Test
	void readsWindows1252FromExcel() {
		byte[] file = "name;straße;ort\nMüller;Hauptstraße 5;Köln".getBytes(Charset.forName("windows-1252"));
		assertThat(AddressCsvParser.parse(file))
				.containsExactly(new AddressRow(2, "Müller", "Hauptstraße 5, Köln"));
	}

	@Test
	void keepsRowsWithMissingValues() {
		var rows = AddressCsvParser.parse(utf8("name;strasse;plz;ort\nLeer\n"));
		assertThat(rows).containsExactly(new AddressRow(2, "Leer", ""));
	}

	@Test
	void rejectsUnknownHeader() {
		assertThatIllegalArgumentException().isThrownBy(() -> AddressCsvParser.parse(utf8("foo;bar\n1;2")));
	}

	private static byte[] utf8(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}

}
