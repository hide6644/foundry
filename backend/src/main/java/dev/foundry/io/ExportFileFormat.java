package dev.foundry.io;

import dev.foundry.exception.FileProcessingException;
import java.util.Locale;

public enum ExportFileFormat {
    CSV("csv", "text/csv; charset=UTF-8", "users.csv"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "users.xlsx"),
    XML("xml", "application/xml; charset=UTF-8", "users.xml");

    private final String paramValue;
    private final String contentType;
    private final String filename;

    ExportFileFormat(String paramValue, String contentType, String filename) {
        this.paramValue = paramValue;
        this.contentType = contentType;
        this.filename = filename;
    }

    public String getParamValue() {
        return paramValue;
    }

    public String getContentType() {
        return contentType;
    }

    public String getFilename() {
        return filename;
    }

    public static ExportFileFormat fromParam(String value) {
        if (value == null || value.isBlank()) {
            throw new FileProcessingException("errors.fileType");
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (ExportFileFormat format : values()) {
            if (format.paramValue.equals(normalized)) {
                return format;
            }
        }
        throw new FileProcessingException("errors.fileType");
    }
}
