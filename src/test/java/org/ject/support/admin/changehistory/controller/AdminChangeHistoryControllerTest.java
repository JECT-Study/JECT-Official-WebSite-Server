package org.ject.support.admin.changehistory.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.ject.support.admin.changehistory.dto.ChangeHistoryResponse;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.admin.changehistory.service.ChangeHistoryQueryService;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.common.audit.actor.AuditActorType;
import org.ject.support.common.data.PageResponse;
import org.ject.support.common.exception.GlobalExceptionHandler;
import org.ject.support.common.response.ObjectMapperConfig;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminChangeHistoryControllerTest extends UnitTestSupport {

    @InjectMocks
    private AdminChangeHistoryController adminChangeHistoryController;

    @Mock
    private ChangeHistoryQueryService changeHistoryQueryService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapperConfig().objectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adminChangeHistoryController)
            .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    }

    @Test
    void 변경이력_목록_조회_성공() throws Exception {
        // given
        var response = new ChangeHistoryResponse(
            10L, "MEMBER", "563", "수정",
            "2026. 12. 07 14:00:00",
            AuditActorType.USER, 1L, "admin@ject.kr"
        );
        Pageable pageable = PageRequest.of(0, 20);
        Page<ChangeHistoryResponse> page = PageResponse.from(List.of(response), pageable, 21);

        given(changeHistoryQueryService.searchChangeHistories(any(), any()))
            .willReturn(page);

        // when, then
        mockMvc.perform(get("/admin/change-histories")
            .param("domain", "MEMBER")
            .param("targetId", "563")
            .param("page", "0")
            .param("size", "20"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(10))
            .andExpect(jsonPath("$.content[0].domain").value("MEMBER"))
            .andExpect(jsonPath("$.content[0].targetId").value("563"))
            .andExpect(jsonPath("$.content[0].actionType").value("수정"))
            .andExpect(jsonPath("$.content[0].changedAt").value("2026. 12. 07 14:00:00"))
            .andExpect(jsonPath("$.content[0].actorType").value("USER"))
            .andExpect(jsonPath("$.content[0].actorId").value(1))
            .andExpect(jsonPath("$.content[0].actorName").value("admin@ject.kr"))
            .andExpect(jsonPath("$.totalElements").value(21))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.number").value(0))
            .andExpect(jsonPath("$.size").value(20));

        verify(changeHistoryQueryService).searchChangeHistories(
            argThat(condition -> condition.domain().equals(ChangeHistoryDomain.MEMBER)
                && condition.targetId().equals("563")),
            any(Pageable.class));
    }

    @Test
    void domain은_필수이고_targetId는_선택이다() throws Exception {
        // given
        Pageable pageable = PageRequest.of(0, 20);
        Page<ChangeHistoryResponse> page = PageResponse.from(List.of(), pageable, 0);
        given(changeHistoryQueryService.searchChangeHistories(any(), any())).willReturn(page);

        // when, then
        mockMvc.perform(get("/admin/change-histories").param("targetId", "563"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/change-histories"))
            .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/change-histories").param("domain", "MEMBER"))
            .andExpect(status().isOk());
    }

    @Test
    void 변경이력_목록_조회는_ADMIN_권한만_허용한다() throws Exception {
        // when
        PreAuthorize preAuthorize = AdminChangeHistoryController.class
            .getMethod("searchChangeHistories", ChangeHistorySearchCondition.class, Pageable.class)
            .getAnnotation(PreAuthorize.class);

        // then
        assertThat(preAuthorize).isNotNull();
        assertThat(preAuthorize.value()).isEqualTo("hasAuthority('ROLE_ADMIN')");
    }
}
