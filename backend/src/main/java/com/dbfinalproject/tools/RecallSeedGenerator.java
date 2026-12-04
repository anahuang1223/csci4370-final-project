package com.dbfinalproject.tools;

import tools.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.InputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Generates a seed script for a fresh recall catalog from the committed CPSC snapshot. */
public final class RecallSeedGenerator {
    private static final int BATCH_SIZE = 200;

    private RecallSeedGenerator() { }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: RecallSeedGenerator <input.json> <output.sql>");
        }
        Path input = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        if (input.equals(output) || (Files.exists(output) && Files.size(output) != 0)) {
            throw new IllegalArgumentException("Refusing to overwrite a nonempty file: " + output);
        }

        List<?> recalls;
        try (InputStream stream = Files.newInputStream(input)) {
            recalls = new ObjectMapper().readValue(stream, List.class);
        }
        if (recalls == null || recalls.isEmpty()) {
            throw new IllegalArgumentException("The recall dataset is empty.");
        }

        Set<Integer> recallIds = new HashSet<>();
        List<String> parents = new ArrayList<>();
        Set<String> products = new LinkedHashSet<>();
        Set<String> manufacturers = new LinkedHashSet<>();
        Set<String> manufacturerLinks = new LinkedHashSet<>();
        Set<String> hazards = new LinkedHashSet<>();
        Set<String> remedies = new LinkedHashSet<>();
        Set<String> upcs = new LinkedHashSet<>();
        int duplicateUpcs = 0;
        int blankNames = 0;
        int blankHazards = 0;
        int blankRemedies = 0;
        int blankUpcs = 0;
        int blankProducts = 0;

        for (Object item : recalls) {
            Map<?, ?> recall = object(item);
            Object rawId = recall.get("RecallID");
            if (!(rawId instanceof Integer id) || id <= 0 || !recallIds.add(id)) {
                throw new IllegalArgumentException("Invalid or duplicate RecallID: " + rawId);
            }
            try {
                String date = text(recall, "RecallDate", 0);
                if (date != null) {
                    date = LocalDateTime.parse(date).toLocalDate().toString();
                }
                String title = required(recall, "Title", 500);
                parents.add(tuple(Integer.toString(id), sql(text(recall, "RecallNumber", 20)),
                        sql(date), sql(title), sql(text(recall, "Description", 0)),
                        sql(text(recall, "URL", 2048)), sql(text(recall, "ConsumerContact", 0))));

                for (Object entry : array(recall, "Products")) {
                    Map<?, ?> product = object(entry);
                    String name = text(product, "Name", 500);
                    String description = text(product, "Description", 0);
                    String type = text(product, "Type", 100);
                    String category = text(product, "CategoryID", 20);
                    String units = text(product, "NumberOfUnits", 500);
                    // A product without a name can still carry useful category information.
                    if (name == null && description == null && type == null && category == null && units == null) {
                        blankProducts++;
                        continue;
                    }
                    products.add(tuple(Integer.toString(id), sql(name), sql(description),
                            sql(type), sql(category), sql(units)));
                }
                for (Object entry : array(recall, "Manufacturers")) {
                    String name = text(object(entry), "Name", 255);
                    if (name == null) { blankNames++; continue; }
                    manufacturers.add(tuple(sql(name)));
                    manufacturerLinks.add(tuple(Integer.toString(id), sql(name)));
                }
                for (Object entry : array(recall, "Hazards")) {
                    String name = text(object(entry), "Name", 0);
                    if (name == null) { blankHazards++; continue; }
                    hazards.add(tuple(Integer.toString(id), sql(name)));
                }
                for (Object entry : array(recall, "Remedies")) {
                    String name = text(object(entry), "Name", 0);
                    if (name == null) { blankRemedies++; continue; }
                    remedies.add(tuple(Integer.toString(id), sql(name)));
                }
                for (Object entry : array(recall, "ProductUPCs")) {
                    String upc = text(object(entry), "UPC", 32);
                    if (upc == null) { blankUpcs++; continue; }
                    if (!upcs.add(tuple(Integer.toString(id), sql(upc)))) duplicateUpcs++;
                }
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException("RecallID " + id + ": " + ex.getMessage(), ex);
            }
        }

        // Publish the finished file only after every source record has been validated.
        Path temporary = Files.createTempFile(output.getParent(), "recall-seed-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                writer.write("-- Generated from database/data/cpsc_recalls.json by RecallSeedGenerator.\n");
                writer.write("-- Import into an empty recall catalog using the MySQL batch client without --force.\n");
                writer.write("-- Does not delete or alter existing user, inventory, receipt or match data.\n\n");
                writer.write("SET NAMES utf8mb4;\nSTART TRANSACTION;\n\n");
                insert(writer, "Recalls (recall_id, recall_number, recall_date, title, description, official_url, consumer_contact)", parents, "");
                insert(writer, "Recall_Products (recall_id, product_name, description, product_type, category_id, number_of_units)", products, "");
                // MySQL applies the actual UNIQUE collation to manufacturer names.
                insert(writer, "Manufacturers (manufacturer_name)", manufacturers,
        " ON DUPLICATE KEY UPDATE manufacturer_name = manufacturer_name");
                writer.write("CREATE TEMPORARY TABLE seed_recall_manufacturers (\n"
                        + "    recall_id INT NOT NULL, manufacturer_name VARCHAR(255) NOT NULL\n"
                        + ") ENGINE=InnoDB;\n\n");
                insert(writer, "seed_recall_manufacturers (recall_id, manufacturer_name)", manufacturerLinks, "");
                writer.write("INSERT INTO Recall_Manufacturers (recall_id, manufacturer_id)\n"
                        + "SELECT DISTINCT s.recall_id, m.manufacturer_id\n"
                        + "FROM seed_recall_manufacturers s\n"
                        + "JOIN Manufacturers m ON m.manufacturer_name = s.manufacturer_name;\n\n"
                        + "DROP TEMPORARY TABLE seed_recall_manufacturers;\n\n");
                insert(writer, "Recall_Hazards (recall_id, hazard_description)", hazards, "");
                insert(writer, "Recall_Remedies (recall_id, remedy_description)", remedies, "");
                insert(writer, "Recall_UPCs (recall_id, upc)", upcs, "");
                writer.write("COMMIT;\n");
            }
            Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }

        System.out.println("Recalls: " + parents.size());
        System.out.println("Recall_Products: " + products.size());
        System.out.println("Manufacturer names (exact distinct): " + manufacturers.size());
        System.out.println("Manufacturer links (before MySQL collation): " + manufacturerLinks.size());
        System.out.println("Recall_Hazards: " + hazards.size());
        System.out.println("Recall_Remedies: " + remedies.size());
        System.out.println("Recall_UPCs: " + upcs.size());
        System.out.println("Duplicate UPC entries removed: " + duplicateUpcs);
        System.out.printf("Blank entries skipped: products=%d, manufacturers=%d, hazards=%d, remedies=%d, UPCs=%d%n",
                blankProducts, blankNames, blankHazards, blankRemedies, blankUpcs);
        System.out.println("Generated: " + output);
    }

    private static Map<?, ?> object(Object value) {
        if (!(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Expected a JSON object.");
        }
        return map;
    }

    private static List<?> array(Map<?, ?> object, String key) {
        Object value = object.get(key);
        if (value == null) return List.of();
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException(key + " must be an array.");
        }
        return list;
    }

    // A limit of zero denotes a MySQL TEXT column (65,535 bytes).
    private static String text(Map<?, ?> object, String key, int limit) {
        Object value = object.get(key);
        if (value == null) return null;
        if (!(value instanceof String string)) {
            throw new IllegalArgumentException(key + " must be a string.");
        }
        String result = string.strip();
        if (result.isEmpty()) return null;
        if ((limit > 0 && result.codePointCount(0, result.length()) > limit)
                || (limit == 0 && result.getBytes(StandardCharsets.UTF_8).length > 65535)) {
            throw new IllegalArgumentException(key + " exceeds its column capacity.");
        }
        return result;
    }

    private static String required(Map<?, ?> object, String key, int limit) {
        String result = text(object, key, limit);
        if (result == null) throw new IllegalArgumentException(key + " is required.");
        return result;
    }

    // Double apostrophes. Encode backslashes and controls as UTF-8 hex so the
    // generated literals work regardless of the MySQL backslash-escape setting.
    private static String sql(String value) {
        if (value == null) return "NULL";
        if (value.codePoints().anyMatch(c -> c == '\\' || Character.isISOControl(c))) {
            return "CONVERT(X'" + HexFormat.of().formatHex(value.getBytes(StandardCharsets.UTF_8)) + "' USING utf8mb4)";
        }
        return "'" + value.replace("'", "''") + "'";
    }

    private static String tuple(String... values) {
        return "(" + String.join(", ", values) + ")";
    }

    // Batch statements instead of issuing tens of thousands of individual INSERTs.
    private static void insert(BufferedWriter writer, String destination,
                               Iterable<String> rows, String suffix) throws IOException {
        int count = 0;
        for (String row : rows) {
            if (count == 0) writer.write("INSERT INTO " + destination + " VALUES\n");
            else writer.write(",\n");
            writer.write(row);
            count++;
            if (count == BATCH_SIZE) {
                writer.write(suffix + ";\n\n");
                count = 0;
            }
        }
        if (count != 0) writer.write(suffix + ";\n\n");
    }
}
