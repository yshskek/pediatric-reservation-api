package com.yshskek.reservation.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 회원가입부터 예약, 조회, 취소까지 API 흐름 전체를 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReservationApiTest {

    @Autowired MockMvc mockMvc;

    private long postAndGetId(String url, String body) throws Exception {
        String json = mockMvc.perform(post(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    @Test
    @DisplayName("예약 흐름: 가입, 병원 등록, 진료 시간 열기, 예약, 내 예약 조회, 취소")
    void reservationFlow() throws Exception {
        long memberId = postAndGetId("/api/members",
                "{\"name\":\"김엄마\",\"phone\":\"010-1111-2222\"}");
        long clinicId = postAndGetId("/api/clinics",
                "{\"name\":\"튼튼소아과\",\"address\":\"서울시 구로구\"}");
        long slotId = postAndGetId("/api/clinics/" + clinicId + "/slots",
                "{\"startAt\":\"2030-01-10T10:00:00\",\"capacity\":1}");

        mockMvc.perform(get("/api/clinics/" + clinicId + "/slots").param("date", "2030-01-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].remainingSeats").value(1));

        long reservationId = postAndGetId("/api/reservations",
                "{\"memberId\":" + memberId + ",\"timeSlotId\":" + slotId + ",\"childName\":\"아기\"}");

        mockMvc.perform(get("/api/members/" + memberId + "/reservations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].clinicName").value("튼튼소아과"))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));

        mockMvc.perform(post("/api/reservations/" + reservationId + "/cancel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));
    }

    @Test
    @DisplayName("정원이 찬 진료 시간을 예약하면 409와 에러 코드를 돌려준다")
    void fullSlotReturnsConflict() throws Exception {
        long mom = postAndGetId("/api/members", "{\"name\":\"김엄마\",\"phone\":\"01011112222\"}");
        long dad = postAndGetId("/api/members", "{\"name\":\"이아빠\",\"phone\":\"01033334444\"}");
        long clinicId = postAndGetId("/api/clinics", "{\"name\":\"튼튼소아과\",\"address\":\"서울시 구로구\"}");
        long slotId = postAndGetId("/api/clinics/" + clinicId + "/slots",
                "{\"startAt\":\"2030-01-10T11:00:00\",\"capacity\":1}");

        postAndGetId("/api/reservations",
                "{\"memberId\":" + mom + ",\"timeSlotId\":" + slotId + ",\"childName\":\"첫째\"}");

        mockMvc.perform(post("/api/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\":" + dad + ",\"timeSlotId\":" + slotId + ",\"childName\":\"둘째\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SLOT_FULL"));
    }

    @Test
    @DisplayName("필수 값이 빠지면 400을 돌려준다")
    void invalidInputReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"phone\":\"010-1111-2222\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }
}
