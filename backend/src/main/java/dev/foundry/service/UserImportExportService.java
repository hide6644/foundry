package dev.foundry.service;

import dev.foundry.domain.User;
import dev.foundry.dto.response.FieldErrorDetail;
import dev.foundry.dto.response.ImportErrorDetail;
import dev.foundry.dto.response.UserImportResponse;
import dev.foundry.exception.ApiValidationException;
import dev.foundry.exception.FileProcessingException;
import dev.foundry.io.CsvUserFileCodec;
import dev.foundry.io.ExcelUserFileCodec;
import dev.foundry.io.ExportFileFormat;
import dev.foundry.io.ExportedUserRow;
import dev.foundry.io.ImportFileType;
import dev.foundry.io.ImportedUserRow;
import dev.foundry.io.XmlUserFileCodec;
import dev.foundry.repository.UserRepository;
import dev.foundry.repository.UserSpecifications;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserImportExportService {

    private static final long MAX_IMPORT_FILE_SIZE_BYTES = 2L * 1024 * 1024;
    private static final int EXPORT_BATCH_SIZE = 200;

    private final CsvUserFileCodec csvCodec;
    private final ExcelUserFileCodec excelCodec;
    private final XmlUserFileCodec xmlCodec;
    private final UserRepository userRepository;
    private final UserImportRowSaver rowSaver;
    private final Validator validator;
    private final MessageSource messageSource;

    public UserImportExportService(
            CsvUserFileCodec csvCodec,
            ExcelUserFileCodec excelCodec,
            XmlUserFileCodec xmlCodec,
            UserRepository userRepository,
            UserImportRowSaver rowSaver,
            Validator validator,
            MessageSource messageSource
    ) {
        this.csvCodec = csvCodec;
        this.excelCodec = excelCodec;
        this.xmlCodec = xmlCodec;
        this.userRepository = userRepository;
        this.rowSaver = rowSaver;
        this.validator = validator;
        this.messageSource = messageSource;
    }

    public UserImportResponse importUsers(ImportFileType fileType, MultipartFile file, Locale locale) {
        validateUploadedFile(file, locale);
        List<ImportedUserRow> rows = parseRows(fileType, file);
        int successCount = 0;
        List<ImportErrorDetail> errors = new ArrayList<>();

        for (ImportedUserRow row : rows) {
            List<ImportErrorDetail> rowErrors = validateRow(row, locale);
            if (!rowErrors.isEmpty()) {
                errors.addAll(rowErrors);
                continue;
            }
            try {
                rowSaver.saveImportedUser(row, locale);
                successCount++;
            } catch (DataIntegrityViolationException ex) {
                String uniqueMessage = alreadyInUseMessage(locale);
                String duplicateField = resolveDuplicateField(row);
                errors.add(new ImportErrorDetail(row.rowNo(), fieldLabel(duplicateField, locale), uniqueMessage));
            }
        }
        return new UserImportResponse(successCount, errors);
    }

    @Transactional(readOnly = true)
    public void exportUsers(
            ExportFileFormat format,
            String username,
            String email,
            Locale locale,
            OutputStream outputStream
    ) {
        Consumer<Consumer<ExportedUserRow>> streamer = rowConsumer -> streamExportedRows(username, email, rowConsumer);

        switch (format) {
            case CSV -> csvCodec.write(outputStream, exportHeaders(locale), streamer);
            case XLSX -> excelCodec.write(outputStream, exportHeaders(locale), streamer);
            case XML -> xmlCodec.write(outputStream, streamer);
        }
    }

    private String[] exportHeaders(Locale locale) {
        return new String[]{
                fieldLabel("username", locale),
                fieldLabel("firstName", locale),
                fieldLabel("lastName", locale),
                fieldLabel("email", locale)
        };
    }

    private void streamExportedRows(String username, String email, Consumer<ExportedUserRow> rowConsumer) {
        Sort sort = Sort.by(Sort.Order.asc("username"), Sort.Order.asc("id"));
        int page = 0;
        Page<User> result;
        do {
            result = userRepository.findAll(
                    UserSpecifications.withFilters(username, email),
                    PageRequest.of(page, EXPORT_BATCH_SIZE, sort)
            );
            for (User user : result.getContent()) {
                rowConsumer.accept(ExportedUserRow.from(user));
            }
            page++;
        } while (result.hasNext());
    }

    private List<ImportedUserRow> parseRows(ImportFileType fileType, MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            return switch (fileType) {
                case CSV -> csvCodec.read(inputStream);
                case EXCEL -> excelCodec.read(inputStream);
                case XML -> xmlCodec.read(inputStream);
            };
        } catch (IOException ex) {
            throw new FileProcessingException("errors.io", ex);
        }
    }

    private List<ImportErrorDetail> validateRow(ImportedUserRow row, Locale locale) {
        ImportRowPayload payload = new ImportRowPayload(
                row.username(),
                row.firstName(),
                row.lastName(),
                row.email()
        );

        Set<ConstraintViolation<ImportRowPayload>> violations = validator.validate(payload);
        List<RowErrorCandidate> candidates = new ArrayList<>();

        for (ConstraintViolation<ImportRowPayload> violation : violations) {
            candidates.add(new RowErrorCandidate(
                    violation.getPropertyPath().toString(),
                    violation.getMessage()
            ));
        }

        String normalizedUsername = User.normalizeUsername(row.username());
        if (normalizedUsername != null && !normalizedUsername.isEmpty()
                && userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            candidates.add(new RowErrorCandidate("username", alreadyInUseMessage(locale)));
        }

        String normalizedEmail = User.normalizeEmail(row.email());
        if (normalizedEmail != null && !normalizedEmail.isEmpty()
                && userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            candidates.add(new RowErrorCandidate("email", alreadyInUseMessage(locale)));
        }

        return candidates.stream()
                .sorted(Comparator.comparing(RowErrorCandidate::field)
                        .thenComparing(RowErrorCandidate::message))
                .map(c -> new ImportErrorDetail(row.rowNo(), fieldLabel(c.field(), locale), c.message()))
                .toList();
    }

    private String resolveDuplicateField(ImportedUserRow row) {
        String normalizedUsername = User.normalizeUsername(row.username());
        if (normalizedUsername != null && !normalizedUsername.isEmpty()
                && userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            return "username";
        }
        String normalizedEmail = User.normalizeEmail(row.email());
        if (normalizedEmail != null && !normalizedEmail.isEmpty()
                && userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return "email";
        }
        return "username";
    }

    private String fieldLabel(String field, Locale locale) {
        return messageSource.getMessage("user." + field, null, field, locale);
    }

    private void validateUploadedFile(MultipartFile file, Locale locale) {
        if (file == null || file.isEmpty()) {
            String message = messageSource.getMessage(
                    "errors.fileRequired",
                    null,
                    "Please select a file to upload.",
                    locale
            );
            throw new ApiValidationException(
                    message,
                    List.of(new FieldErrorDetail("file", "FILE_REQUIRED", message))
            );
        }
        if (file.getSize() > MAX_IMPORT_FILE_SIZE_BYTES) {
            String message = messageSource.getMessage(
                    "errors.fileTooLarge",
                    null,
                    "File size must be 2MB or less.",
                    locale
            );
            throw new ApiValidationException(
                    message,
                    List.of(new FieldErrorDetail("file", "FILE_TOO_LARGE", message))
            );
        }
    }

    private String alreadyInUseMessage(Locale locale) {
        return messageSource.getMessage("errors.unique", null, "already in use", locale);
    }

    private record RowErrorCandidate(String field, String message) {
    }

    private record ImportRowPayload(
            @NotBlank
            @Size(min = 3, max = 32)
            @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "{foundry.validation.Username.message}")
            String username,
            @NotBlank @Size(max = 64) String firstName,
            @Size(max = 64) String lastName,
            @NotBlank @Email @Size(max = 255) String email
    ) {
    }
}
