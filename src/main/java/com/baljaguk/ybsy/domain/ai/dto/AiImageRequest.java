package com.baljaguk.ybsy.domain.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Base64;

/** AI 에 보여 줄 캡처. 저장하지 않고 로그에도 남기지 않는다. */
public record AiImageRequest(
        @Schema(description = "이미지 형식", allowableValues = {"image/jpeg", "image/png", "image/webp", "image/gif"}, example = "image/jpeg")
        @NotNull(message = "이미지 형식을 알려 주세요.")
        @Pattern(regexp = "image/(jpeg|png|webp|gif)", message = "JPEG·PNG·WebP·GIF 이미지만 쓸 수 있어요.")
        String mediaType,

        @Schema(description = "base64 글자. 앞의 \"data:image/jpeg;base64,\" 는 빼고 보낸다. 4,000,000자(약 3MB)까지")
        @NotBlank(message = "이미지가 비어 있어요.")
        @Size(max = MAX_DATA, message = "이미지가 너무 커요. 더 작은 캡처로 해 보세요.")
        String data
) {

    private static final int MAX_DATA = 4_000_000;

    /** 깨진 이미지를 Claude 에 보내면 실패해도 하루 횟수가 줄어서, 그 전에 거른다. */
    @Schema(hidden = true)
    @AssertTrue(message = "이미지를 읽을 수 없어요. 다시 올려 주세요.")
    public boolean isDataDecodable() {
        if (data == null || data.isBlank() || data.length() > MAX_DATA) return true; // 위의 검사가 알려 준다
        try {
            Base64.getDecoder().decode(data);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** 기본 toString 은 이미지 전체를 글자로 만든다. 실수로 로그에 찍혀도 남지 않게 한다. */
    @Override
    public String toString() {
        return "AiImageRequest[mediaType=" + mediaType + "]";
    }
}
