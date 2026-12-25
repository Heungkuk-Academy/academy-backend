package com.heungkuk.academy.domain.dashboard.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.KpiSection;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.SatisfactionSection;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.TodayClassroomItem;
import com.heungkuk.academy.domain.reservation.repository.ClassroomReservationRepository;
import com.heungkuk.academy.domain.survey.repository.SurveyRepository;
import com.heungkuk.academy.domain.survey.repository.SurveyRepository.SatisfactionStats;
import com.heungkuk.academy.global.entity.LogNames;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j(topic = LogNames.DASHBOARD)
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final ClassroomReservationRepository classroomReservationRepository;
    private final SurveyRepository surveyRepository;

    @Override
    public DashboardResponse getDashboard() {
        long startTime = System.currentTimeMillis();
        SatisfactionStats stats = surveyRepository.getSatisfactionStats();

        DashboardResponse response = DashboardResponse.builder()
                .kpi(buildKpi(stats))
                .todayClassrooms(buildTodayClassrooms(LocalDate.now()))
                .satisfaction(buildSatisfaction(stats))
                .build();

        log.info("대시보드 조회: 오늘 강의실={}건, 설문={}건, 소요시간={}ms",
                response.getTodayClassrooms().size(), response.getKpi().getSurveyCount(),
                System.currentTimeMillis() - startTime);
        return response;
    }

    /** 상단 '설문 만족도' 카드: 전체 평균 점수와 응답 건수 */
    private KpiSection buildKpi(SatisfactionStats stats) {
        return KpiSection.builder()
                .surveyScore(calculateSurveyScore(stats))
                .surveyCount(stats.getTotal() != null ? stats.getTotal() : 0)
                .build();
    }

    /** '오늘 강의실 현황'과 '금일 이용 업체' 카드: 오늘 예약된 강의실 목록 (취소 제외) */
    private List<TodayClassroomItem> buildTodayClassrooms(LocalDate today) {
        return classroomReservationRepository.findTodayClassrooms(today).stream()
                .map(c -> TodayClassroomItem.builder()
                        .reservationId(c.getReservation().getId())
                        .classroom(c.getClassroom())
                        .organization(c.getReservation().getOrganization())
                        .purpose(c.getReservation().getPurpose())
                        .people(c.getReservation().getPeople())
                        .build())
                .toList();
    }

    /** 하단 '설문 만족도 요약': 항목별 평균 점수. 응답이 없는 항목은 0점 */
    private SatisfactionSection buildSatisfaction(SatisfactionStats stats) {
        return SatisfactionSection.builder()
                .staffService(safeAvg(stats.getStaffService()))
                .cleanliness(safeAvg(stats.getCleanliness()))
                .facilities(safeAvg(stats.getFacilities()))
                .cafeteria(safeAvg(stats.getCafeteria()))
                .pricing(safeAvg(stats.getPricing()))
                .totalCount(stats.getTotal() != null ? stats.getTotal() : 0)
                .build();
    }

    /** 항목별 평균의 평균. 응답이 하나도 없는 항목(예: 식당 전원 '이용 안함')은 0점이 아니라 제외한다 */
    private double calculateSurveyScore(SatisfactionStats stats) {
        double average = Stream.of(stats.getStaffService(), stats.getCleanliness(),
                        stats.getFacilities(), stats.getCafeteria(), stats.getPricing())
                .filter(Objects::nonNull)
                .mapToDouble(this::safeAvg)
                .average()
                .orElse(0);
        return safeAvg(average);
    }

    /** 소수 첫째 자리까지 반올림. 응답이 없어 평균이 null이면 0 */
    private double safeAvg(Double val) {
        return val != null ? Math.round(val * 10.0) / 10.0 : 0.0;
    }
}
