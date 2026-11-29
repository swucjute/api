package com.swucjute.api.domain.member.dto.request;

import com.swucjute.api.domain.member.entity.Gender;
import com.swucjute.api.global.common.RegexPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 교적 등록 요청. 청년부 등록 조회에서 입력한 이름·생년월일·전화번호에 성별만 추가한다. */
public record ChurchRegistrationCreateRequest(
    @NotBlank(message = "이름은 필수입니다") @Size(max = 50, message = "이름은 50자 이하여야 합니다") String name,
    @NotNull(message = "성별은 필수입니다") Gender gender,
    @NotNull(message = "생년월일은 필수입니다") @Past(message = "생년월일은 과거 날짜여야 합니다") LocalDate birthDate,
    @NotBlank(message = "연락처는 필수입니다")
        @Pattern(regexp = RegexPatterns.PHONE_NUMBER, message = RegexPatterns.PHONE_NUMBER_MESSAGE)
        String phoneNumber) {}
