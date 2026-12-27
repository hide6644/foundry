package dev.foundry.controller;

import dev.foundry.dto.request.UserImportForm;
import dev.foundry.dto.response.UserImportResponse;
import dev.foundry.io.ExportFileFormat;
import dev.foundry.service.UserImportExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
@Tag(name = "Admin Users Transfer", description = "Bulk user import and export endpoints")
public class AdminUserTransferController {

    private final UserImportExportService importExportService;

    public AdminUserTransferController(UserImportExportService importExportService) {
        this.importExportService = importExportService;
    }

    @PostMapping(
            value = "/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Operation(summary = "Bulk import users from CSV, Excel, or XML", operationId = "importAdminUsers")
    public UserImportResponse importUsers(@Valid @ModelAttribute UserImportForm form) {
        Locale locale = LocaleContextHolder.getLocale();
        return importExportService.importUsers(form.getFileType(), form.getFile(), locale);
    }

    @GetMapping(value = "/export")
    @Operation(summary = "Bulk export users as CSV, Excel, or XML (password excluded)", operationId = "exportAdminUsers")
    public ResponseEntity<StreamingResponseBody> exportUsers(
            @RequestParam String format,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String email
    ) {
        ExportFileFormat exportFormat = ExportFileFormat.fromParam(format);
        Locale locale = LocaleContextHolder.getLocale();
        StreamingResponseBody body = outputStream ->
                importExportService.exportUsers(exportFormat, username, email, locale, outputStream);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(exportFormat.getContentType()));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(exportFormat.getFilename()).build()
        );
        return ResponseEntity.ok().headers(headers).body(body);
    }
}
