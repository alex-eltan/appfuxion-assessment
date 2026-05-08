package com.example.appfuxion_assessment.campaign.application;

import com.opencsv.CSVReader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.FileNotFoundException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
public class CsvParser {

    public record CsvRow(String recipientId, String email, String phone) {}

    private static final int MAX_ROWS = 5_000_000;

    public List<CsvRow> parseCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File cannot be null or empty");
        }

        List<CsvRow> rows = new ArrayList<>();

        try (CSVReader reader = new CSVReader(new InputStreamReader(file.getInputStream(), "UTF-8"))) {
            reader.readNext();

            String[] line;
            int lineNumber = 1;

            while ((line = reader.readNext()) != null) {
                lineNumber++;

                if (lineNumber > MAX_ROWS) {
                    throw new IllegalArgumentException("Line number " + lineNumber + " exceeds maximum number of rows");
                } else {
                    String recipientId = "", email = "", phone = "";
                    boolean emailEmpty = true, phoneEmpty = true;

                    if (line[0] != null && !line[0].isEmpty()) {
                        recipientId = line[0];
                    } else {
                        throw new IllegalArgumentException("Recipient id cannot be empty");
                    }

                    if (line[1] != null && !line[1].isEmpty()) {
                        email = line[1];

                        emailEmpty = false;
                    }

                    if (line[2] != null && !line[2].isEmpty()) {
                        phone = line[2];

                        phoneEmpty = false;
                    }

                    if (emailEmpty && phoneEmpty) {
                        throw new IllegalArgumentException("At least one of Email or phone is required");
                    }

                    rows.add(new CsvRow(recipientId, email, phone));
                }
            }

        } catch  (Exception e) {
            throw new IllegalArgumentException("Error reading file", e);
        }

        log.info("Parsed {} records from file {}", rows.size(), file.getOriginalFilename());

        return rows;







    }
}
