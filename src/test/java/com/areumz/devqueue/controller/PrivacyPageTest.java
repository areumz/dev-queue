package com.areumz.devqueue.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class PrivacyPageTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void anonymousCanSeeUsageBehaviorNotice() throws Exception {
        mockMvc.perform(get("/privacy"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("서비스 이용 행동")))
                .andExpect(content().string(containsString("서비스 개선과 추천에 씁니다")));
    }
}
