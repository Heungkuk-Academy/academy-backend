package com.heungkuk.academy.domain.dashboard.service;

import com.heungkuk.academy.domain.dashboard.dto.response.DashboardResponse;

public interface DashboardService {
    /** 대시보드 화면에 필요한 설문 만족도와 오늘 강의실 현황을 한 번에 조회 */
    DashboardResponse getDashboard();
}
