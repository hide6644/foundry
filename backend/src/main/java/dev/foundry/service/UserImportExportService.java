package dev.foundry.service;

import dev.foundry.domain.User;
import dev.foundry.dto.response.ImportErrorDetail;
import dev.foundry.dto.response.UserImportResponse;
import dev.foundry.exception.FileProcessingException;
import dev.foundry.io.CsvUserFileCodec;
import dev.foundry.io.ExcelUserFileCodec;
import dev.foundry.io.ExportFileFormat;
import dev.foundry.io.ExportedUserRow;
import dev.foundry.io.ImportFileType;
import dev.foundry.io.ImportedUserRow;
import dev.foundry.io.XmlUserFileCodec;
import dev.foundry.repository.UserRepository;
import dev.foundry.validation.BasicLatin;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserImportExportService {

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
                rowSaver.saveImportedUser(row);
                successCount++;
            } catch (DataIntegrityViolationException ex) {
                String uniqueMessage = alreadyInUseMessage(locale);
                errors.add(new ImportErrorDetail(row.rowNo(), fieldLabel("username", locale), uniqueMessage));
            }
        }
        return new UserImportResponse(successCount, errors);
    }

    @Transactional(readOnly = true)
    public byte[] exportUsers(ExportFileFormat format, Locale locale) {
        List<ExportedUserRow> rows = userRepository.findAll(Sort.by(Sort.Direction.ASC, "username")).stream()
                .map(ExportedUserRow::from)
                .toList();

        return switch (format) {
            case CSV -> csvCodec.write(rows, locale);
            case XLSX -> excelCodec.write(rows, locale);
            case XML -> xmlCodec.write(rows);
        };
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
                row.password(),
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

        String normalizedEmail = row.email() == null ? null : row.email().trim().toLowerCase(Locale.ROOT);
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

    private String fieldLabel(String field, Locale locale) {
        return messageSource.getMessage("user." + field, null, field, locale);
    }

    private String alreadyInUseMessage(Locale locale) {
        return locale != null && Locale.JAPANESE.getLanguage().equals(locale.getLanguage())
                ? "既に使われています。"
                : "already in use";
    }

    private record RowErrorCandidate(String field, String message) {
    }

    private record ImportRowPayload(
            @NotBlank @BasicLatin @Size(min = 6, max = 16) String username,
            @NotBlank @Size(min = 6, max = 80) String password,
            @NotBlank @Size(max = 64) String firstName,
            @Size(max = 64) String lastName,
            @NotBlank @Email @Size(max = 64) String email
    ) {
    }
}
