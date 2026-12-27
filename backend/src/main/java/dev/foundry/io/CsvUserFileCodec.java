package dev.foundry.io;

import com.opencsv.CSVReader;
import com.opencsv.CSVWriter;
import com.opencsv.exceptions.CsvValidationException;
import dev.foundry.exception.FileProcessingException;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class CsvUserFileCodec {

    public List<ImportedUserRow> read(InputStream inputStream) {
        try (BufferedReader bufferedReader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8)
        );
             CSVReader csvReader = new CSVReader(bufferedReader)) {
            List<ImportedUserRow> rows = new ArrayList<>();
            // Skip header row (line 1), stripping optional UTF-8 BOM
            String[] header = csvReader.readNext();
            if (header == null) {
                return rows;
            }

            String[] columns;
            int rowNo = 2;
            while ((columns = csvReader.readNext()) != null) {
                if (isAllBlank(columns)) {
                    rowNo++;
                    continue;
                }
                rows.add(new ImportedUserRow(
                        rowNo,
                        stripBomIfFirst(valueAt(columns, 0)),
                        valueAt(columns, 1),
                        valueAt(columns, 2),
                        valueAt(columns, 3),
                        valueAt(columns, 4)
                ));
                rowNo++;
            }
            return rows;
        } catch (CsvValidationException ex) {
            throw new FileProcessingException("errors.convert", ex);
        } catch (IOException ex) {
            throw new FileProcessingException("errors.io", ex);
        }
    }

    public byte[] write(List<ExportedUserRow> rows, Locale locale) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             OutputStreamWriter osw = new OutputStreamWriter(out, StandardCharsets.UTF_8);
             CSVWriter writer = new CSVWriter(osw)) {
            writer.writeNext(ExportedUserRow.headersFor(locale), true);
            for (ExportedUserRow row : rows) {
                writer.writeNext(new String[]{
                        nullToEmpty(row.username()),
                        nullToEmpty(row.firstName()),
                        nullToEmpty(row.lastName()),
                        nullToEmpty(row.email())
                }, true);
            }
            writer.flush();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new FileProcessingException("errors.convert", ex);
        }
    }

    private String valueAt(String[] columns, int index) {
        if (index >= columns.length) {
            return null;
        }
        String value = columns[index];
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean isAllBlank(String[] columns) {
        for (String col : columns) {
            if (col != null && !col.isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String stripBomIfFirst(String value) {
        if (value != null && value.startsWith("\uFEFF")) {
            String stripped = value.substring(1).trim();
            return stripped.isEmpty() ? null : stripped;
        }
        return value;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
