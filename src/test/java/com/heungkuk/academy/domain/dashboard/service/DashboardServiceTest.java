package com.heungkuk.academy.domain.dashboard.service;

import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.KpiSection;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.SatisfactionSection;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.TodayClassroomItem;
import com.heungkuk.academy.domain.reservation.entity.ClassroomReservation;
import com.heungkuk.academy.domain.reservation.entity.Reservation;
import com.heungkuk.academy.domain.reservation.repository.ClassroomReservationRepository;
import com.heungkuk.academy.domain.survey.repository.SurveyRepository;
import com.heungkuk.academy.domain.survey.repository.SurveyRepository.SatisfactionStats;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock ClassroomReservationRepository classroomReservationRepository;
    @Mock SurveyRepository surveyRepository;

    @InjectMocks DashboardServiceImpl dashboardService;

    // ==================== 설문 만족도 - 항목별 평균 (satisfaction) ====================

    @Test
    @DisplayName("항목별 평균을 소수 첫째 자리로 반올림해 각 항목 필드에 그대로 넣는다.")
    void satisfaction_eachItemMappedAndRounded() {
        // given (항목마다 다른 값이라 필드가 서로 바뀌면 실패한다)
        givenStats(stats(4.12, 3.27, 2.31, 1.46, 4.88, 20L));
        givenNoClassrooms();

        // when
        SatisfactionSection satisfaction = dashboardService.getDashboard().getSatisfaction();

        // then
        assertThat(satisfaction.getStaffService()).isEqualTo(4.1);
        assertThat(satisfaction.getCleanliness()).isEqualTo(3.3);
        assertThat(satisfaction.getFacilities()).isEqualTo(2.3);
        assertThat(satisfaction.getCafeteria()).isEqualTo(1.5);
        assertThat(satisfaction.getPricing()).isEqualTo(4.9);
    }

    @ParameterizedTest(name = "평균 {0} → {1}")
    @CsvSource({"4.25, 4.3", "4.249, 4.2", "4.26, 4.3", "3.75, 3.8", "1.04, 1.0", "5.0, 5.0"})
    @DisplayName("항목 평균은 소수 첫째 자리에서 반올림한다. (.x5 는 올림)")
    void satisfaction_roundingBoundary(double raw, double expected) {
        // given
        givenStats(stats(raw, null, null, null, null, 3L));
        givenNoClassrooms();

        // when
        DashboardResponse response = dashboardService.getDashboard();

        // then
        assertThat(response.getSatisfaction().getStaffService()).isEqualTo(expected);
        assertThat(response.getKpi().getSurveyScore()).isEqualTo(expected);
    }

    @Test
    @DisplayName("응답이 없는 항목(평균 null)은 항목 점수 0 으로 응답한다.")
    void satisfaction_nullItemIsZero() {
        // given
        givenStats(stats(null, 4.0, null, 3.0, null, 2L));
        givenNoClassrooms();

        // when
        SatisfactionSection satisfaction = dashboardService.getDashboard().getSatisfaction();

        // then
        assertThat(satisfaction.getStaffService()).isZero();
        assertThat(satisfaction.getCleanliness()).isEqualTo(4.0);
        assertThat(satisfaction.getFacilities()).isZero();
        assertThat(satisfaction.getCafeteria()).isEqualTo(3.0);
        assertThat(satisfaction.getPricing()).isZero();
    }

    // ==================== 설문 만족도 - 전체 평균 (kpi.surveyScore) ====================

    @Test
    @DisplayName("전체 점수는 다섯 항목 평균의 평균이다.")
    void surveyScore_averageOfItems() {
        // given (5+4+3+4+5 = 21, 21/5 = 4.2)
        givenStats(stats(5.0, 4.0, 3.0, 4.0, 5.0, 10L));
        givenNoClassrooms();

        // when
        KpiSection kpi = dashboardService.getDashboard().getKpi();

        // then
        assertThat(kpi.getSurveyScore()).isEqualTo(4.2);
    }

    @Test
    @DisplayName("응답이 없는 항목은 0점으로 넣지 않고 전체 평균 계산에서 뺀다.")
    void surveyScore_nullItemExcluded() {
        // given (식당 응답 없음: 5+5+5+4 = 19, 19/4 = 4.75 → 4.8. 0점으로 넣으면 3.8)
        givenStats(stats(5.0, 5.0, 5.0, null, 4.0, 6L));
        givenNoClassrooms();

        // when
        DashboardResponse response = dashboardService.getDashboard();

        // then
        assertThat(response.getKpi().getSurveyScore()).isEqualTo(4.8);
        assertThat(response.getSatisfaction().getCafeteria()).isZero();
    }

    @Test
    @DisplayName("전체 평균도 소수 첫째 자리에서 반올림한다. (4.25 → 4.3)")
    void surveyScore_roundingBoundary() {
        // given (응답 있는 항목 4.0, 4.5 → 평균 4.25)
        givenStats(stats(4.0, 4.5, null, null, null, 2L));
        givenNoClassrooms();

        // when
        KpiSection kpi = dashboardService.getDashboard().getKpi();

        // then
        assertThat(kpi.getSurveyScore()).isEqualTo(4.3);
    }

    @Test
    @DisplayName("설문 응답이 하나도 없으면 전체 점수, 항목 점수, 건수가 모두 0 이다.")
    void noSurvey_allZero() {
        // given
        givenStats(stats(null, null, null, null, null, 0L));
        givenNoClassrooms();

        // when
        DashboardResponse response = dashboardService.getDashboard();

        // then
        assertThat(response.getKpi().getSurveyScore()).isZero();
        assertThat(response.getKpi().getSurveyCount()).isZero();
        SatisfactionSection satisfaction = response.getSatisfaction();
        assertThat(List.of(satisfaction.getStaffService(), satisfaction.getCleanliness(),
                satisfaction.getFacilities(), satisfaction.getCafeteria(), satisfaction.getPricing()))
                .containsOnly(0.0);
        assertThat(satisfaction.getTotalCount()).isZero();
    }

    // ==================== 설문 응답 건수 (surveyCount / totalCount) ====================

    @Test
    @DisplayName("응답 건수는 kpi.surveyCount 와 satisfaction.totalCount 양쪽에 들어간다.")
    void surveyCount_inKpiAndSatisfaction() {
        // given
        givenStats(stats(4.0, 4.0, 4.0, 4.0, 4.0, 37L));
        givenNoClassrooms();

        // when
        DashboardResponse response = dashboardService.getDashboard();

        // then
        assertThat(response.getKpi().getSurveyCount()).isEqualTo(37L);
        assertThat(response.getSatisfaction().getTotalCount()).isEqualTo(37L);
    }

    @Test
    @DisplayName("응답 건수가 null 이면 양쪽 모두 0 으로 응답한다.")
    void surveyCount_nullIsZero() {
        // given
        givenStats(stats(null, null, null, null, null, null));
        givenNoClassrooms();

        // when
        DashboardResponse response = dashboardService.getDashboard();

        // then
        assertThat(response.getKpi().getSurveyCount()).isZero();
        assertThat(response.getSatisfaction().getTotalCount()).isZero();
    }

    @Test
    @DisplayName("만족도 통계는 한 번만 조회해 kpi 와 satisfaction 에 함께 쓴다.")
    void satisfactionStats_queriedOnce() {
        // given
        givenStats(stats(4.0, 4.0, 4.0, 4.0, 4.0, 5L));
        givenNoClassrooms();

        // when
        dashboardService.getDashboard();

        // then
        verify(surveyRepository, times(1)).getSatisfactionStats();
    }

    // ==================== 오늘 강의실 (todayClassrooms) ====================

    @Test
    @DisplayName("오늘 날짜로 강의실 예약을 한 번 조회한다.")
    void todayClassrooms_queriedWithToday() {
        // given
        givenStats(emptyStats());
        givenNoClassrooms();

        // when (호출 전후 날짜 사이인지 확인 → 자정에 걸쳐 실행돼도 깨지지 않는다)
        LocalDate before = LocalDate.now();
        dashboardService.getDashboard();
        LocalDate after = LocalDate.now();

        // then
        ArgumentCaptor<LocalDate> captor = ArgumentCaptor.forClass(LocalDate.class);
        verify(classroomReservationRepository, times(1)).findTodayClassrooms(captor.capture());
        assertThat(captor.getValue()).isBetween(before, after);
    }

    @Test
    @DisplayName("강의실 예약의 강의실과 예약의 id, 업체, 목적, 인원을 응답 항목에 넣는다.")
    void todayClassrooms_fieldMapping() {
        // given (강의실 예약 id 와 예약 id 를 다르게 둬서 서로 바뀌면 실패한다)
        Reservation reservation = reservation(7L, "테스트업체A", "신입 교육", 30);
        givenStats(emptyStats());
        given(classroomReservationRepository.findTodayClassrooms(any()))
                .willReturn(List.of(classroom(100L, reservation, "301호")));

        // when
        List<TodayClassroomItem> items = dashboardService.getDashboard().getTodayClassrooms();

        // then
        assertThat(items).hasSize(1);
        TodayClassroomItem item = items.get(0);
        assertThat(item.getReservationId()).isEqualTo(7L);
        assertThat(item.getClassroom()).isEqualTo("301호");
        assertThat(item.getOrganization()).isEqualTo("테스트업체A");
        assertThat(item.getPurpose()).isEqualTo("신입 교육");
        assertThat(item.getPeople()).isEqualTo(30);
    }

    @Test
    @DisplayName("여러 건이면 조회된 순서를 유지하고, 한 예약의 강의실 여러 개는 각각 항목이 된다.")
    void todayClassrooms_multipleKeepOrder() {
        // given (강의실 이름순도, 예약 id 순도 아닌 순서)
        Reservation first = reservation(7L, "테스트업체A", "신입 교육", 30);
        Reservation second = reservation(8L, "테스트업체B", "워크숍", 12);
        givenStats(emptyStats());
        given(classroomReservationRepository.findTodayClassrooms(any())).willReturn(List.of(
                classroom(100L, first, "301호"),
                classroom(101L, second, "201호"),
                classroom(102L, first, "302호")));

        // when
        List<TodayClassroomItem> items = dashboardService.getDashboard().getTodayClassrooms();

        // then
        assertThat(items)
                .extracting(TodayClassroomItem::getReservationId, TodayClassroomItem::getClassroom,
                        TodayClassroomItem::getOrganization)
                .containsExactly(
                        tuple(7L, "301호", "테스트업체A"),
                        tuple(8L, "201호", "테스트업체B"),
                        tuple(7L, "302호", "테스트업체A"));
    }

    @Test
    @DisplayName("오늘 예약된 강의실이 없으면 null 이 아니라 빈 목록을 응답한다.")
    void todayClassrooms_empty() {
        // given
        givenStats(emptyStats());
        givenNoClassrooms();

        // when
        DashboardResponse response = dashboardService.getDashboard();

        // then
        assertThat(response.getTodayClassrooms()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("예약 인원이 비어 있으면 0 이 아니라 null 로 응답한다.")
    void todayClassrooms_peopleNull() {
        // given
        Reservation reservation = reservation(7L, "테스트업체A", "신입 교육", null);
        givenStats(emptyStats());
        given(classroomReservationRepository.findTodayClassrooms(any()))
                .willReturn(List.of(classroom(100L, reservation, "301호")));

        // when
        List<TodayClassroomItem> items = dashboardService.getDashboard().getTodayClassrooms();

        // then
        assertThat(items).singleElement()
                .satisfies(item -> assertThat(item.getPeople()).isNull());
    }

    // ==================== 테스트용 함수 ====================

    private void givenStats(SatisfactionStats stats) {
        given(surveyRepository.getSatisfactionStats()).willReturn(stats);
    }

    private void givenNoClassrooms() {
        given(classroomReservationRepository.findTodayClassrooms(any())).willReturn(List.of());
    }

    private static SatisfactionStats emptyStats() {
        return stats(null, null, null, null, null, 0L);
    }

    // DB 가 돌려주는 프로젝션 대신 쓰는 고정 값
    private static SatisfactionStats stats(Double staffService, Double cleanliness, Double facilities,
            Double cafeteria, Double pricing, Long total) {
        return new SatisfactionStats() {
            @Override public Double getStaffService() { return staffService; }
            @Override public Double getCleanliness() { return cleanliness; }
            @Override public Double getFacilities() { return facilities; }
            @Override public Double getCafeteria() { return cafeteria; }
            @Override public Double getPricing() { return pricing; }
            @Override public Long getTotal() { return total; }
        };
    }

    private static Reservation reservation(Long id, String organization, String purpose, Integer people) {
        return Reservation.builder().id(id).organization(organization).purpose(purpose)
                .people(people).status("확정").build();
    }

    private static ClassroomReservation classroom(Long id, Reservation reservation, String classroom) {
        return ClassroomReservation.builder().id(id).reservation(reservation).classroom(classroom)
                .reservedDate(LocalDate.of(2026, 1, 15)).build();
    }
}
