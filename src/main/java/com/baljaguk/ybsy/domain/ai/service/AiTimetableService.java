package com.baljaguk.ybsy.domain.ai.service;

import com.baljaguk.ybsy.domain.ai.dto.AiTimetableRequest;
import com.baljaguk.ybsy.domain.ai.dto.AiTimetableResponse;
import com.baljaguk.ybsy.domain.ai.dto.AiTimetableResponse.TimetableClass;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** 시간표 글·캡처에서 수업 읽기 (FR-03-11, 원본 Edge Function estimate-hours 의 timetable). 저장하지 않는다. */
@Service
@RequiredArgsConstructor
public class AiTimetableService {

    private static final int MAX_CLASSES = 15;
    private static final int MAX_TITLE = 30; // plans.title 과 같다
    private static final int MAX_SCHEDULE = 60;

    private final AiCaller aiCaller;

    public AiTimetableResponse read(Long userId, AiTimetableRequest request) {
        AiCaller.Answer answer = aiCaller.call(userId, AiTimetablePrompt.of(request));
        return new AiTimetableResponse(clean(answer.json().path("classes")), answer.remaining());
    }

    /** 이름 없는 수업은 빼고, 이름이 같으면 먼저 나온 것만 남긴다. 나머지 이상한 값은 null 로 두어 사용자가 채우게 한다. */
    private List<TimetableClass> clean(JsonNode classes) {
        if (!classes.isArray()) {
            throw AiCaller.badAnswer("classes");
        }
        Set<String> seen = new HashSet<>();
        List<TimetableClass> result = new ArrayList<>();
        for (JsonNode item : classes) {
            String title = text(item.path("title"), MAX_TITLE);
            if (title == null || !seen.add(title)) continue;
            result.add(new TimetableClass(title, credits(item.path("credits")), text(item.path("schedule"), MAX_SCHEDULE)));
            if (result.size() == MAX_CLASSES) break;
        }
        return result;
    }

    private String text(JsonNode value, int max) {
        if (!value.isString() || value.asString().isBlank()) return null;
        String text = value.asString().strip();
        return text.length() > max ? text.substring(0, max).strip() : text;
    }

    private Integer credits(JsonNode value) {
        return value.isInt() && value.asInt() >= 1 && value.asInt() <= 12 ? value.asInt() : null;
    }
}
