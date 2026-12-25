package com.heungkuk.academy.domain.dashboard.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.KpiSection;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.SatisfactionSection;
import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse.TodayClassroomItem;
import com.heungkuk.academy.domain.dashboard.service.DashboardService;
import com.heungkuk.academy.global.exception.ErrorCode;
import com.heungkuk.academy.global.security.config.SecurityConfig;
import com.heungkuk.academy.global.security.handler.JwtAccessDeniedHandler;
import com.heungkuk.academy.global.security.handler.JwtAuthenticationEntryPoint;
import com.heungkuk.academy.global.security.jwt.JwtAuthenticationFilter;
import com.heungkuk.academy.global.security.jwt.JwtProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * DashboardController 의 HTTP 응답 모양과 권한만 확인한다. (계산 로직은 DashboardServiceTest)
 */
@WebMvcTest(controllers = DashboardController.class,
        properties = "app.cors.allowed-origins=http://localhost:3000")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class})
class DashboardControllerTest {

    private static final String URL = "/v1/admin/dashboard";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    @MockitoBean DashboardService dashboardService;
    @MockitoBean JwtProvider jwtProvider;
    // AcademyApplication 의 @EnableJpaAuditing 때문에 필요 (JPA metamodel must not be empty 방지)
    @MockitoBean JpaMetamodelMappingContext jpaMetamodelMappingContext;

    // ==================== 대시보드 조회 (getDashboard) ====================

    @ParameterizedTest(name = "{0}")
    @MethodSource("loggedInUsers")
    @DisplayName("로그인한 일반 직원과 관리자 모두 대시보드를 조회할 수 있다.")
    void getDashboard_loggedIn_200(String name, RequestPostProcessor user) throws Exception {
        // given
        given(dashboardService.getDashboard()).willReturn(sampleResponse());

        // when & then
        mockMvc.perform(get(URL).with(user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(dashboardService).getDashboard();
    }

    @Test
    @DisplayName("서비스가 준 값을 kpi, todayClassrooms, satisfaction 필드 그대로 응답한다.")
    void getDashboard_responseFields() throws Exception {
        // given
        given(dashboardService.getDashboard()).willReturn(sampleResponse());

        // when & then
        mockMvc.perform(get(URL).with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kpi.surveyScore").value(4.3))
                .andExpect(jsonPath("$.data.kpi.surveyCount").value(37))
                .andExpect(jsonPath("$.data.todayClassrooms", hasSize(2)))
                .andExpect(jsonPath("$.data.todayClassrooms[0].reservationId").value(7))
                .andExpect(jsonPath("$.data.todayClassrooms[0].classroom").value("301호"))
                .andExpect(jsonPath("$.data.todayClassrooms[0].organization").value("테스트업체A"))
                .andExpect(jsonPath("$.data.todayClassrooms[0].purpose").value("신입 교육"))
                .andExpect(jsonPath("$.data.todayClassrooms[0].people").value(30))
                .andExpect(jsonPath("$.data.todayClassrooms[1].reservationId").value(8))
                .andExpect(jsonPath("$.data.todayClassrooms[1].classroom").value("201호"))
                .andExpect(jsonPath("$.data.satisfaction.staffService").value(4.1))
                .andExpect(jsonPath("$.data.satisfaction.cleanliness").value(3.3))
                .andExpect(jsonPath("$.data.satisfaction.facilities").value(2.3))
                .andExpect(jsonPath("$.data.satisfaction.cafeteria").value(0.0))
                .andExpect(jsonPath("$.data.satisfaction.pricing").value(4.9))
                .andExpect(jsonPath("$.data.satisfaction.totalCount").value(37));
    }

    @Test
    @DisplayName("예약 인원이 null 이면 people 키는 남기고 값은 null 로 응답한다.")
    void getDashboard_peopleNull() throws Exception {
        // given
        given(dashboardService.getDashboard()).willReturn(sampleResponse());

        // when
        JsonNode item = readData(staff()).get("todayClassrooms").get(1);

        // then
        assertThat(item.has("people")).isTrue();
        assertThat(item.get("people").isNull()).isTrue();
    }

    @Test
    @DisplayName("지운 필드(monthlyData, recentSurveys, 지난 kpi 항목)는 응답에 없고 정해진 필드만 있다.")
    void getDashboard_removedFieldsAbsent() throws Exception {
        // given
        given(dashboardService.getDashboard()).willReturn(sampleResponse());

        // when
        JsonNode data = readData(staff());

        // then
        assertThat(fieldNames(data)).containsExactlyInAnyOrder("kpi", "todayClassrooms", "satisfaction")
                .doesNotContain("monthlyData", "recentSurveys");
        assertThat(fieldNames(data.get("kpi"))).containsExactlyInAnyOrder("surveyScore", "surveyCount")
                .doesNotContain("monthlyReservations", "monthlyChange", "todayCheckIn", "todayPeople");
        assertThat(fieldNames(data.get("todayClassrooms").get(0))).containsExactlyInAnyOrder(
                "reservationId", "classroom", "organization", "purpose", "people");
        assertThat(fieldNames(data.get("satisfaction"))).containsExactlyInAnyOrder(
                "staffService", "cleanliness", "facilities", "cafeteria", "pricing", "totalCount");
    }

    @Test
    @DisplayName("오늘 강의실이 없으면 todayClassrooms 는 빈 배열로 응답한다.")
    void getDashboard_emptyClassrooms() throws Exception {
        // given
        given(dashboardService.getDashboard()).willReturn(DashboardResponse.builder()
                .kpi(KpiSection.builder().build())
                .todayClassrooms(List.of())
                .satisfaction(SatisfactionSection.builder().build())
                .build());

        // when & then
        mockMvc.perform(get(URL).with(staff()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todayClassrooms").isArray())
                .andExpect(jsonPath("$.data.todayClassrooms", hasSize(0)))
                .andExpect(jsonPath("$.data.kpi.surveyScore").value(0.0))
                .andExpect(jsonPath("$.data.kpi.surveyCount").value(0));
    }

    // ==================== 인증 / 권한 ====================

    @Test
    @DisplayName("로그인하지 않으면 401 을 응답하고 서비스를 호출하지 않는다.")
    void getDashboard_unauthenticated_401() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(ErrorCode.UNAUTHORIZED.getMessage()));

        verifyNoInteractions(dashboardService);
    }

    @Test
    @DisplayName("일반 직원의 Bearer access 토큰으로도 대시보드를 조회할 수 있다.")
    void getDashboard_bearerAccessToken_200() throws Exception {
        // given
        given(jwtProvider.isAccessToken("access-token")).willReturn(true);
        given(jwtProvider.getUserId("access-token")).willReturn("staff02");
        given(jwtProvider.getRole("access-token")).willReturn("ROLE_USER");
        given(dashboardService.getDashboard()).willReturn(sampleResponse());

        // when & then
        mockMvc.perform(get(URL).header("Authorization", "Bearer access-token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("access 토큰이 아닌 토큰(refresh 등)을 Bearer 로 보내면 401 을 응답한다.")
    void getDashboard_bearerNotAccessToken_401() throws Exception {
        // given
        given(jwtProvider.isAccessToken("refresh-token")).willReturn(false);

        // when & then
        mockMvc.perform(get(URL).header("Authorization", "Bearer refresh-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(ErrorCode.UNAUTHORIZED.getMessage()));

        verifyNoInteractions(dashboardService);
    }

    static Stream<Arguments> loggedInUsers() {
        return Stream.of(
                Arguments.of("일반 직원", staff()),
                Arguments.of("관리자", admin()));
    }

    // ==================== 테스트용 함수 ====================

    // 항목마다 다른 값이라 필드가 서로 바뀌면 실패한다. 두 번째 강의실은 인원 null
    private static DashboardResponse sampleResponse() {
        List<TodayClassroomItem> classrooms = new ArrayList<>();
        classrooms.add(TodayClassroomItem.builder().reservationId(7L).classroom("301호")
                .organization("테스트업체A").purpose("신입 교육").people(30).build());
        classrooms.add(TodayClassroomItem.builder().reservationId(8L).classroom("201호")
                .organization("테스트업체B").purpose("워크숍").people(null).build());
        return DashboardResponse.builder()
                .kpi(KpiSection.builder().surveyScore(4.3).surveyCount(37L).build())
                .todayClassrooms(classrooms)
                .satisfaction(SatisfactionSection.builder().staffService(4.1).cleanliness(3.3)
                        .facilities(2.3).cafeteria(0.0).pricing(4.9).totalCount(37L).build())
                .build();
    }

    private JsonNode readData(RequestPostProcessor user) throws Exception {
        String body = mockMvc.perform(get(URL).with(user))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("data");
    }

    private static List<String> fieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    // 로그인한 관리자 (principal 은 String userId)
    private static RequestPostProcessor admin() {
        return authentication(new UsernamePasswordAuthenticationToken("admin01", null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    // 로그인한 일반 직원 (principal 은 String userId)
    private static RequestPostProcessor staff() {
        return authentication(new UsernamePasswordAuthenticationToken("staff01", null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }
}
