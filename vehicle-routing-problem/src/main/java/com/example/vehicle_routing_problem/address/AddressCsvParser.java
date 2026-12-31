package com.example.vehicle_routing_problem.address;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/**
 * Liest CSV mit den Spalten {@code name;strasse;plz;ort} oder {@code name;adresse}.
 * Trennzeichen (Semikolon, Komma, Tab) und Zeichensatz (UTF-8, Windows-1252) werden erkannt,
 * weil Excel je nach Einstellung unterschiedlich exportiert.
 */
final class AddressCsvParser {

	private AddressCsvParser() {
	}

	static List<AddressRow> parse(byte[] file) {
		String text = decode(file).strip();
		CSVFormat format = CSVFormat.DEFAULT.builder()
				.setDelimiter(detectDelimiter(text.lines().findFirst().orElse("")))
				.setHeader()
				.setSkipHeaderRecord(true)
				.setTrim(true)
				.get();

		try (CSVParser parser = CSVParser.parse(new StringReader(text), format)) {
			List<String> columns = parser.getHeaderNames().stream().map(AddressCsvParser::normalize).toList();
			if (!columns.contains("adresse") && !(columns.contains("strasse") && columns.contains("ort"))) {
				throw new IllegalArgumentException(
						"Die Kopfzeile braucht die Spalten strasse, plz und ort oder eine Spalte adresse.");
			}
			List<AddressRow> rows = new ArrayList<>();
			for (CSVRecord record : parser) {
				String address = columns.contains("adresse")
						? value(record, columns, "adresse")
						: joinNonBlank(", ",
								value(record, columns, "strasse"),
								joinNonBlank(" ", value(record, columns, "plz"), value(record, columns, "ort")));
				String name = value(record, columns, "name");
				rows.add(new AddressRow((int) record.getRecordNumber() + 1, name.isEmpty() ? address : name, address));
			}
			return rows;
		}
		catch (IOException | UncheckedIOException e) {
			throw new IllegalArgumentException("Die Datei ist kein gültiges CSV.", e);
		}
	}

	private static String decode(byte[] file) {
		String text;
		try {
			text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file)).toString();
		}
		catch (CharacterCodingException e) {
			text = new String(file, Charset.forName("windows-1252"));
		}
		return text.startsWith("\uFEFF") ? text.substring(1) : text;
	}

	private static char detectDelimiter(String header) {
		return header.contains(";") ? ';' : header.contains("\t") ? '\t' : ',';
	}

	private static String normalize(String column) {
		return column.strip().toLowerCase(Locale.GERMAN).replace("ß", "ss");
	}

	private static String value(CSVRecord record, List<String> columns, String column) {
		int index = columns.indexOf(column);
		return index >= 0 && index < record.size() ? record.get(index) : "";
	}

	private static String joinNonBlank(String separator, String... parts) {
		return Stream.of(parts).filter(part -> !part.isBlank()).collect(Collectors.joining(separator));
	}

}
