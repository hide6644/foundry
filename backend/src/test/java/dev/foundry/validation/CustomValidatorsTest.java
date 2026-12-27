package dev.foundry.validation;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

class CustomValidatorsTest {

    private static Validator validator;

    @BeforeAll
    static void setUp() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    @Test
    void basicLatinAcceptsAsciiAndRejectsJapanese() {
        assertThat(validator.validate(new LatinBean("user_123!"))).isEmpty();
        assertThat(validator.validate(new LatinBean(null))).isEmpty();
        assertThat(validator.validate(new LatinBean("あいう"))).hasSize(1);
    }

    @Test
    void hiraganaAndKatakanaValidateCharacterBlocks() {
        assertThat(validator.validate(new KanaBean("あいう", "アイウ"))).isEmpty();
        assertThat(validator.validate(new KanaBean("アイウ", "アイウ")))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("hiragana");
        assertThat(validator.validate(new KanaBean("あいう", "abc")))
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactly("katakana");
    }

    @Test
    void compareStringsBindsErrorToFirstProperty() {
        assertThat(validator.validate(new ConfirmPasswordBean("secret12", "secret12"))).isEmpty();

        Set<ConstraintViolation<ConfirmPasswordBean>> violations = validator.validate(
                new ConfirmPasswordBean("different", "secret12")
        );
        assertThat(violations).hasSize(1);
        ConstraintViolation<ConfirmPasswordBean> violation = violations.iterator().next();
        assertThat(violation.getPropertyPath().toString()).isEqualTo("confirmPassword");
        assertThat(violation.getMessage()).isEqualTo("must match the password");
    }

    @Test
    void fileValidatorsCheckEmptyAndMaxSize() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);
        MockMultipartFile okFile = new MockMultipartFile("file", "ok.csv", "text/csv", new byte[128]);
        MockMultipartFile tooLargeFile = new MockMultipartFile("file", "big.csv", "text/csv", new byte[2 * 1024 * 1024 + 1]);

        assertThat(validator.validate(new UploadBean(null))).hasSize(1);
        assertThat(validator.validate(new UploadBean(emptyFile))).hasSize(1);
        assertThat(validator.validate(new UploadBean(okFile))).isEmpty();
        assertThat(validator.validate(new UploadBean(tooLargeFile)))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("must be less than 2MB");
    }

    private record UploadBean(@NotEmptyFile @MaxFileSize(max = 2, unitSign = "M") MultipartFile file) {
    }

    private record LatinBean(@BasicLatin String value) {
    }

    private record KanaBean(@Hiragana String hiragana, @Katakana String katakana) {
    }

    @CompareStrings(
            propertyNames = {"confirmPassword", "password"},
            comparisonMode = StringComparisonMode.EQUAL,
            message = "{common.validator.constraints.ConfirmPassword.message}"
    )
    private record ConfirmPasswordBean(String confirmPassword, String password) {
    }
}
