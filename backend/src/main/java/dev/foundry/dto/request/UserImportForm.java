package dev.foundry.dto.request;

import dev.foundry.io.ImportFileType;
import dev.foundry.validation.MaxFileSize;
import dev.foundry.validation.NotEmptyFile;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.multipart.MultipartFile;

@Schema(description = "Multipart form for bulk user import")
public class UserImportForm {

    @NotNull
    @Schema(description = "Import file format (XML, EXCEL, CSV)", requiredMode = Schema.RequiredMode.REQUIRED)
    private ImportFileType fileType;

    @NotEmptyFile
    @MaxFileSize(max = 2, unitSign = "M")
    @Schema(description = "File to import (max 2MB)", type = "string", format = "binary", requiredMode = Schema.RequiredMode.REQUIRED)
    private MultipartFile file;

    public ImportFileType getFileType() {
        return fileType;
    }

    public void setFileType(ImportFileType fileType) {
        this.fileType = fileType;
    }

    public MultipartFile getFile() {
        return file;
    }

    public void setFile(MultipartFile file) {
        this.file = file;
    }
}
