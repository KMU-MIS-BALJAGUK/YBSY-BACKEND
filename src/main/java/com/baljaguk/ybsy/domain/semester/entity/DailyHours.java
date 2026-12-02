package com.baljaguk.ybsy.domain.semester.entity;

/**
 * 요일별로 쓸 수 있는 시간 [월~일] (원본 daily_hours smallint[7]).
 *
 * <p>숫자 7개를 따로 넘기면 순서를 헷갈리기 쉬워서 한 덩어리로 묶었다. 만들 때 원본 규칙을 확인하므로,
 * 이 객체가 있다는 것 자체가 "각 0~24, 한 주 합계 1 이상"을 지킨 값이라는 뜻이다.
 * 한 주 합계(원본 available_hours)는 저장하지 않고 {@link #total()} 로 계산한다.
 */
public record DailyHours(int mon, int tue, int wed, int thu, int fri, int sat, int sun) {

    public static final int MAX_PER_DAY = 24;
    public static final int MIN_WEEKLY_TOTAL = 1;

    public DailyHours {
        for (int hours : new int[] {mon, tue, wed, thu, fri, sat, sun}) {
            if (hours < 0 || hours > MAX_PER_DAY) {
                throw new IllegalArgumentException("요일별 시간은 0~" + MAX_PER_DAY + "시간이어야 합니다: " + hours);
            }
        }
        if (mon + tue + wed + thu + fri + sat + sun < MIN_WEEKLY_TOTAL) {
            throw new IllegalArgumentException("한 주에 쓸 수 있는 시간이 " + MIN_WEEKLY_TOTAL + "시간 이상이어야 합니다");
        }
    }

    /** 한 주에 쓸 수 있는 시간 (원본 available_hours). */
    public int total() {
        return mon + tue + wed + thu + fri + sat + sun;
    }
}
