package dev.foundry.io;

import dev.foundry.exception.FileProcessingException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

@Component
public class ExcelUserFileCodec {

    private static final int IMPORT_COLUMN_COUNT = 5;

    public List<ImportedUserRow> read(InputStream inputStream) {
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            List<ImportedUserRow> rows = new ArrayList<>();
            if (workbook.getNumberOfSheets() == 0) {
                return rows;
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();

            int rowIndex = 1; // Row index 1 = 2nd row (header is row 1)
            while (true) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    break;
                }
                String[] values = new String[IMPORT_COLUMN_COUNT];
                boolean allBlank = true;
                for (int col = 0; col < IMPORT_COLUMN_COUNT; col++) {
                    Cell cell = row.getCell(col);
                    String raw = cell == null ? "" : formatter.formatCellValue(cell);
                    String trimmed = raw.trim();
                    if (!trimmed.isEmpty()) {
                        values[col] = trimmed;
                        allBlank = false;
                    }
                }
                if (allBlank) {
                    break;
                }
                rows.add(new ImportedUserRow(
                        rowIndex + 1,
                        values[0],
                        values[1],
                        values[2],
                        values[3],
                        values[4]
                ));
                rowIndex++;
            }
            return rows;
        } catch (IOException ex) {
            throw new FileProcessingException("errors.io", ex);
        } catch (RuntimeException ex) {
            throw new FileProcessingException("errors.convert", ex);
        }
    }

    public byte[] write(List<ExportedUserRow> rows, Locale locale) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("users");
            String[] headers = ExportedUserRow.headersFor(locale);

            Row headerRow = sheet.createRow(0);
            for (int col = 0; col < headers.length; col++) {
                headerRow.createCell(col).setCellValue(headers[col]);
            }

            int rowIndex = 1;
            for (ExportedUserRow user : rows) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(nullToEmpty(user.username()));
                row.createCell(1).setCellValue(nullToEmpty(user.firstName()));
                row.createCell(2).setCellValue(nullToEmpty(user.lastName()));
                row.createCell(3).setCellValue(nullToEmpty(user.email()));
            }

            for (int col = 0; col < headers.length; col++) {
                sheet.autoSizeColumn(col);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new FileProcessingException("errors.convert", ex);
        }
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
