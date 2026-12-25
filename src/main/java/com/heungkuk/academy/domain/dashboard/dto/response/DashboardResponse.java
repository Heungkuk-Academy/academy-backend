package com.heungkuk.academy.domain.dashboard.dto.response;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class DashboardResponse {

    private KpiSection kpi;
    private List<TodayClassroomItem> todayClassrooms;
    private SatisfactionSection satisfaction;

    /** 상단 '설문 만족도' 카드 */
    @Getter
    @Builder
    public static class KpiSection {
        /** 전체 평균 점수 (5점 만점, 응답이 없으면 0) */
        private double surveyScore;
        /** 응답 건수 */
        private long surveyCount;
    }

    /** 오늘 예약된 강의실 1개 */
    @Getter
    @Builder
    public static class TodayClassroomItem {
        private Long reservationId;
        private String classroom;
        private String organization;
        private String purpose;
        private Integer people;
    }

    /** 설문 항목별 평균 점수 (1~5점, 높을수록 만족, 0이면 응답 없음) */
    @Getter
    @Builder
    public static class SatisfactionSection {
        private double staffService;
        private double cleanliness;
        private double facilities;
        private double cafeteria;
        private double pricing;
        private long totalCount;
    }
}
